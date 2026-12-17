package com.salon.ai.recommendation;

import com.salon.ai.AiImage;
import com.salon.ai.AiProperties;
import com.salon.ai.imagegen.PreviewImageService;
import com.salon.client.Client;
import com.salon.client.ClientRepository;
import com.salon.common.AfterCommit;
import com.salon.common.BadRequestException;
import com.salon.common.ConflictException;
import com.salon.common.NotFoundException;
import com.salon.common.QuotaExceededException;
import com.salon.common.UuidV7;
import com.salon.media.PhotoService;
import com.salon.tenant.CurrentTenant;
import com.salon.tenant.TenantContext;
import com.salon.visit.Visit;
import com.salon.visit.VisitRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * AI style ideas: a request is recorded as PENDING and answered in the background
 * ({@link RecommendationRunner}); the styles are then saved and a preview image is queued for each.
 * Needs photo consent; limited per salon per month.
 */
@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);
    private static final int MAX_STYLES = 5;
    private static final int HISTORY_VISITS = 5;
    private static final int RECENT_LIMIT = 10;

    private final RecommendationRepository recommendations;
    private final RecommendedStyleRepository styles;
    private final ClientRepository clients;
    private final VisitRepository visits;
    private final PhotoService photos;
    private final PreviewImageService previews;
    private final StyleAdvisor advisor;
    private final RecommendationRunner runner;
    private final CurrentTenant currentTenant;
    private final TransactionTemplate tx;
    private final AiProperties props;
    private final Clock clock;

    public RecommendationService(RecommendationRepository recommendations, RecommendedStyleRepository styles,
            ClientRepository clients, VisitRepository visits, PhotoService photos, PreviewImageService previews,
            StyleAdvisor advisor, RecommendationRunner runner, CurrentTenant currentTenant, TransactionTemplate tx,
            AiProperties props, Clock clock) {
        this.recommendations = recommendations;
        this.styles = styles;
        this.clients = clients;
        this.visits = visits;
        this.photos = photos;
        this.previews = previews;
        this.advisor = advisor;
        this.runner = runner;
        this.currentTenant = currentTenant;
        this.tx = tx;
        this.props = props;
        this.clock = clock;
    }

    @Transactional
    public RecommendationResponse start(UUID clientId, RecommendationRequest request) {
        TenantContext tenant = currentTenant.require();
        Client client = clients.findActive(clientId).orElseThrow(() -> new NotFoundException("Client not found"));
        if (!client.hasPhotoConsent()) {
            throw new ConflictException("This client hasn't given photo consent, so their photos can't be used for style ideas");
        }
        String contentType = photos.contentTypeOf(clientId, request.photoId());
        if (!AiImage.SUPPORTED.contains(contentType)) {
            throw new BadRequestException("Use a JPEG, PNG or WebP photo for style ideas");
        }
        Instant monthStart = LocalDate.now(clock.withZone(ZoneOffset.UTC)).withDayOfMonth(1)
            .atStartOfDay(ZoneOffset.UTC).toInstant();
        if (recommendations.countByCreatedAtGreaterThanEqual(monthStart) >= props.monthlyIdeaLimit()) {
            throw new QuotaExceededException("Your salon has used all %d style idea requests for this month"
                .formatted(props.monthlyIdeaLimit()));
        }
        String brief = request.brief() == null ? "" : request.brief().strip();
        Recommendation rec = recommendations.save(new Recommendation(UuidV7.next(clock), clientId, request.photoId(),
            tenant.staffId(), Map.of("brief", brief), advisor.model()));
        AfterCommit.run(() -> runner.runAsync(tenant, rec.getId()));
        return toResponses(List.of(rec)).getFirst();
    }

    @Transactional(readOnly = true)
    public List<RecommendationResponse> recentForClient(UUID clientId) {
        currentTenant.require();
        clients.findActive(clientId).orElseThrow(() -> new NotFoundException("Client not found"));
        return toResponses(recommendations.findByClientIdOrderByCreatedAtDescIdDesc(clientId, Limit.of(RECENT_LIMIT)));
    }

    @Transactional(readOnly = true)
    public RecommendationResponse get(UUID id) {
        currentTenant.require();
        return toResponses(List.of(find(id))).getFirst();
    }

    /** Marks one style as the one the client picked (only one per request). */
    @Transactional
    public RecommendationResponse choose(UUID styleId) {
        currentTenant.require();
        RecommendedStyle chosen = findStyle(styleId);
        for (RecommendedStyle s : styles.findByRecommendationId(chosen.getRecommendationId())) {
            if (s.getId().equals(styleId)) {
                s.choose(clock.instant());
            } else {
                s.unchoose();
            }
        }
        return toResponses(List.of(find(chosen.getRecommendationId()))).getFirst();
    }

    /** Queues a fresh preview image for one style. */
    @Transactional
    public RecommendationResponse regeneratePreview(UUID styleId) {
        currentTenant.require();
        RecommendedStyle style = findStyle(styleId);
        previews.enqueue(List.of(style.getId()));
        return toResponses(List.of(find(style.getRecommendationId()))).getFirst();
    }

    /**
     * Background step: builds an anonymous brief, asks the advisor, saves the styles and queues previews.
     * Must run inside the requester's {@code TenantScope}; holds no transaction during the AI call.
     */
    public void generate(UUID recommendationId) {
        try {
            StyleAdvisor.StyleBrief brief = tx.execute(status -> buildBrief(recommendationId));
            if (brief == null) {
                return;
            }
            StyleAdvice advice = validate(advisor.suggest(brief));
            tx.executeWithoutResult(status -> saveAdvice(recommendationId, advice));
        } catch (StyleAdvisorException e) {
            markFailed(recommendationId, e.getMessage());
        } catch (NotFoundException | ConflictException e) {
            markFailed(recommendationId, "The photo is no longer available for style ideas.");
        } catch (RuntimeException e) {
            log.error("Style ideas {} failed", recommendationId, e);
            markFailed(recommendationId, "Something went wrong making style ideas. Try again.");
        }
    }

    private StyleAdvisor.StyleBrief buildBrief(UUID recommendationId) {
        Recommendation rec = recommendations.findById(recommendationId).orElse(null);
        if (rec == null || rec.getStatus() != RecommendationStatus.PENDING) {
            return null;
        }
        Client client = clients.findActive(rec.getClientId()).orElseThrow(() -> new NotFoundException("Client not found"));
        List<StyleAdvisor.PastVisit> history = visits
            .findByClientIdOrderByVisitedAtDesc(rec.getClientId(), Limit.of(HISTORY_VISITS)).stream()
            .map(RecommendationService::anonymous).toList();
        var photo = photos.contentForAi(rec.getSourcePhotoId());
        AiImage.Prepared image = AiImage.prepare(photo.bytes(), photo.contentType());
        return new StyleAdvisor.StyleBrief(image.bytes(), image.contentType(),
            client.getHairType() == null ? null : client.getHairType().name(), history,
            rec.getPreferences().get("brief"));
    }

    /** Only style, services and formula: visit notes are free text and may hold personal details. */
    private static StyleAdvisor.PastVisit anonymous(Visit v) {
        return new StyleAdvisor.PastVisit(v.getVisitedAt().atZone(ZoneOffset.UTC).toLocalDate().toString(),
            v.getStyleName(), v.getServices().stream().map(Enum::name).toList(), v.getColourFormula());
    }

    static StyleAdvice validate(StyleAdvice advice) {
        if (advice == null || advice.styles() == null || advice.styles().isEmpty()) {
            throw new StyleAdvisorException("No style ideas came back. Try again.");
        }
        List<StyleAdvice.Style> valid = new ArrayList<>();
        for (StyleAdvice.Style s : advice.styles().subList(0, Math.min(MAX_STYLES, advice.styles().size()))) {
            if (s == null || blank(s.name()) || blank(s.description()) || blank(s.rationale())
                    || blank(s.imagePrompt()) || s.maintenanceLevel() == null) {
                throw new StyleAdvisorException("Some style ideas came back incomplete. Try again.");
            }
            valid.add(new StyleAdvice.Style(clip(s.name(), 200), clip(s.description(), 2000),
                clip(s.rationale(), 2000), s.maintenanceLevel(), clip(s.imagePrompt(), 2000)));
        }
        return new StyleAdvice(valid);
    }

    private void saveAdvice(UUID recommendationId, StyleAdvice advice) {
        Recommendation rec = recommendations.findById(recommendationId).orElse(null);
        if (rec == null) {
            return; // client or photo erased meanwhile
        }
        List<UUID> styleIds = new ArrayList<>();
        int position = 1;
        for (StyleAdvice.Style s : advice.styles()) {
            styleIds.add(styles.save(new RecommendedStyle(UuidV7.next(clock), recommendationId, position++, s)).getId());
        }
        rec.complete(clock.instant());
        previews.enqueue(styleIds);
    }

    private void markFailed(UUID recommendationId, String message) {
        tx.executeWithoutResult(status -> recommendations.findById(recommendationId)
            .ifPresent(r -> r.fail(message, clock.instant())));
    }

    private Recommendation find(UUID id) {
        return recommendations.findById(id).orElseThrow(() -> new NotFoundException("Style ideas not found"));
    }

    private RecommendedStyle findStyle(UUID id) {
        return styles.findById(id).orElseThrow(() -> new NotFoundException("Style not found"));
    }

    private List<RecommendationResponse> toResponses(List<Recommendation> recs) {
        Map<UUID, List<RecommendedStyle>> stylesByRec = styles
            .findByRecommendationIdInOrderByPositionAsc(recs.stream().map(Recommendation::getId).toList()).stream()
            .collect(Collectors.groupingBy(RecommendedStyle::getRecommendationId));
        var previewByStyle = previews.latestFor(stylesByRec.values().stream().flatMap(List::stream)
            .map(RecommendedStyle::getId).toList());
        Instant now = clock.instant();
        return recs.stream().map(r -> new RecommendationResponse(r.getId(), r.getClientId(), r.getSourcePhotoId(),
                photos.urlFor(r.getSourcePhotoId()), r.getPreferences().get("brief"), r.getModel(), r.getStatus(),
                r.getErrorMessage(), r.getCreatedAt() == null ? now : r.getCreatedAt(), r.getCompletedAt(),
                stylesByRec.getOrDefault(r.getId(), List.of()).stream()
                    .sorted(Comparator.comparingInt(RecommendedStyle::getPosition))
                    .map(s -> new RecommendationResponse.StyleResponse(s.getId(), s.getPosition(), s.getName(),
                        s.getDescription(), s.getRationale(), s.getMaintenanceLevel(), s.getChosenAt() != null,
                        previewByStyle.get(s.getId())))
                    .toList()))
            .toList();
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String clip(String s, int max) {
        String t = s.strip();
        return t.length() <= max ? t : t.substring(0, max);
    }
}
