import { http, HttpResponse } from "msw";
import type {
  Client,
  ClientInput,
  ClientSummary,
  Page,
  Photo,
  PhotoKind,
  Visit,
  VisitInput,
} from "../api/clients";
import type { StyleIdea, StyleIdeas } from "../api/styleIdeas";
import { clients, me, staff, swatchUrl, visitsByClient } from "./fixtures";

/*
 * An in-memory stand-in for the backend, shared by `npm run dev:mock` and component tests.
 * Changes last until the page reloads (or, in tests, until `resetMockDb`).
 */

const PAGE_SIZE = 20;

type Db = {
  clients: Client[];
  visits: Record<string, Visit[]>;
  /** Photos not attached to a visit (e.g. taken for style ideas). */
  loosePhotos: Record<string, Photo[]>;
  ideas: StyleIdeas[];
  /** How many times each style-ideas request has been read, to fake background progress. */
  polls: Record<string, number>;
};

let db: Db;
export function resetMockDb() {
  db = {
    clients: structuredClone(clients),
    visits: structuredClone(visitsByClient),
    loosePhotos: {},
    ideas: [],
    polls: {},
  };
}
resetMockDb();

let counter = 0;
const newId = () =>
  `0193ffff-0000-7000-8000-${String(++counter).padStart(12, "0")}`;

/** Keyset paging over an already-sorted list: the cursor is the id of the last item seen. */
function pageOf<T extends { id: string }>(
  items: T[],
  cursor: string | null,
): Page<T> {
  const start = cursor ? items.findIndex((item) => item.id === cursor) + 1 : 0;
  const slice = items.slice(start, start + PAGE_SIZE);
  const hasMore = start + PAGE_SIZE < items.length;
  return {
    items: slice,
    nextCursor: hasMore ? slice[slice.length - 1].id : null,
  };
}

const problem = (status: number, detail: string) =>
  HttpResponse.json(
    { type: "about:blank", title: "Error", status, detail },
    { status, headers: { "Content-Type": "application/problem+json" } },
  );
const notFound = (what = "Client") => problem(404, `${what} not found`);

const findClient = (id: unknown) => db.clients.find((c) => c.id === id);
const allPhotos = (clientId: string) => [
  ...(db.visits[clientId] ?? []).flatMap((v) => v.photos),
  ...(db.loosePhotos[clientId] ?? []),
];
const findVisit = (visitId: unknown) => {
  for (const visits of Object.values(db.visits)) {
    const visit = visits.find((v) => v.id === visitId);
    if (visit) return visit;
  }
  return undefined;
};

function withoutPhotos(visit: Visit, client: Client): Visit {
  return client.photoConsent ? visit : { ...visit, photos: [] };
}

function deletePhotosOf(clientId: string) {
  for (const visit of db.visits[clientId] ?? []) visit.photos = [];
  db.loosePhotos[clientId] = [];
  db.ideas = db.ideas.filter((i) => i.clientId !== clientId);
}

function toVisit(
  clientId: string,
  id: string,
  input: VisitInput,
  photos: Photo[],
): Visit {
  return {
    id,
    clientId,
    ...input,
    services: [...new Set(input.services)],
    stylistName:
      staff.find((s) => s.id === input.stylistId)?.displayName ?? null,
    photos,
  };
}

/**
 * The text fields of a multipart upload. Read from the raw body because `request.formData()` can't
 * build File objects under jsdom in tests; the mock doesn't need the file itself.
 */
async function multipartTextFields(request: Request) {
  const raw = await request.text();
  const fields: Record<string, string> = {};
  for (const match of raw.matchAll(/name="([^"]+)"\r\n\r\n([^\r]*)\r\n/g))
    fields[match[1]] = match[2];
  return fields;
}

const sortVisits = (visits: Visit[]) =>
  visits.sort((a, b) => b.visitedAt.localeCompare(a.visitedAt));

const ideaTemplates: Omit<
  StyleIdea,
  "id" | "position" | "chosen" | "preview"
>[] = [
  {
    name: "Soft layered lob",
    description:
      "Collarbone length with long, soft layers and a gentle curtain fringe.",
    rationale:
      "Keeps enough length to tie up while taking weight out of dense hair.",
    maintenanceLevel: "MEDIUM",
  },
  {
    name: "Lived-in bronde",
    description:
      "Root drop to a natural level 6 with face-framing pieces glossed to level 8.",
    rationale:
      "Grows out softly from the current balayage, so visits can be further apart.",
    maintenanceLevel: "LOW",
  },
  {
    name: "Long shag",
    description:
      "Shoulder-grazing shag with choppy layers that bring out the natural wave.",
    rationale: "Works with the wave pattern instead of against it.",
    maintenanceLevel: "MEDIUM",
  },
];
const previewColours = ["#9c7a5b", "#b08b62", "#6f5038"];

/** Fakes the backend's background work: each read moves a request one step on. */
function advance(ideas: StyleIdeas) {
  const polls = (db.polls[ideas.id] = (db.polls[ideas.id] ?? 0) + 1);
  if (ideas.status === "PENDING" && polls >= 2) {
    ideas.status = "COMPLETED";
    ideas.completedAt = new Date().toISOString();
    ideas.styles = ideaTemplates.map((t, i) => ({
      ...t,
      id: newId(),
      position: i + 1,
      chosen: false,
      preview: {
        status: "QUEUED",
        url: null,
        errorMessage: null,
        placeholder: true,
      },
    }));
  } else if (ideas.status === "COMPLETED") {
    ideas.styles.forEach((style, i) => {
      if (style.preview?.status === "QUEUED")
        style.preview = {
          status: "RUNNING",
          url: null,
          errorMessage: null,
          placeholder: true,
        };
      else if (style.preview?.status === "RUNNING")
        style.preview = {
          status: "SUCCEEDED",
          url: swatchUrl(previewColours[i % 3]),
          errorMessage: null,
          placeholder: true,
        };
    });
  }
  return ideas;
}

const findStyle = (styleId: unknown) => {
  for (const ideas of db.ideas) {
    const style = ideas.styles.find((s) => s.id === styleId);
    if (style) return { ideas, style };
  }
  return undefined;
};

export const handlers = [
  http.get("*/api/public/info", () =>
    HttpResponse.json({ name: "salon-service", status: "ok" }),
  ),
  http.get("*/api/me", () => HttpResponse.json(me)),
  http.get("*/api/staff", () => HttpResponse.json(staff)),

  http.get("*/api/clients", ({ request }) => {
    const params = new URL(request.url).searchParams;
    const search = params.get("q")?.trim().toLowerCase() ?? "";
    const summaries: ClientSummary[] = db.clients
      .filter((c) => c.fullName.toLowerCase().includes(search))
      .sort((a, b) => a.fullName.localeCompare(b.fullName))
      .map((c) => ({
        id: c.id,
        fullName: c.fullName,
        lastVisitAt: db.visits[c.id]?.[0]?.visitedAt ?? null,
      }));
    return HttpResponse.json(pageOf(summaries, params.get("cursor")));
  }),

  http.post("*/api/clients", async ({ request }) => {
    const input = (await request.json()) as ClientInput;
    const client: Client = {
      id: newId(),
      ...input,
      photoConsentAt: input.photoConsent ? new Date().toISOString() : null,
    };
    db.clients.push(client);
    return HttpResponse.json(client, { status: 201 });
  }),

  http.get("*/api/clients/:clientId", ({ params }) => {
    const client = findClient(params.clientId);
    return client ? HttpResponse.json(client) : notFound();
  }),

  http.put("*/api/clients/:clientId", async ({ params, request }) => {
    const client = findClient(params.clientId);
    if (!client) return notFound();
    const input = (await request.json()) as ClientInput;
    if (client.photoConsent && !input.photoConsent) deletePhotosOf(client.id);
    const consentAt = input.photoConsent
      ? (client.photoConsentAt ?? new Date().toISOString())
      : null;
    Object.assign(client, input, { photoConsentAt: consentAt });
    return HttpResponse.json(client);
  }),

  http.delete("*/api/clients/:clientId", ({ params }) => {
    const client = findClient(params.clientId);
    if (!client) return notFound();
    db.clients = db.clients.filter((c) => c !== client);
    delete db.visits[client.id];
    deletePhotosOf(client.id);
    return new HttpResponse(null, { status: 204 });
  }),

  http.get("*/api/clients/:clientId/visits", ({ params, request }) => {
    const client = findClient(params.clientId);
    if (!client) return notFound();
    const cursor = new URL(request.url).searchParams.get("cursor");
    const visits = (db.visits[client.id] ?? []).map((v) =>
      withoutPhotos(v, client),
    );
    return HttpResponse.json(pageOf(visits, cursor));
  }),

  http.post("*/api/clients/:clientId/visits", async ({ params, request }) => {
    const client = findClient(params.clientId);
    if (!client) return notFound();
    const visit = toVisit(
      client.id,
      newId(),
      (await request.json()) as VisitInput,
      [],
    );
    db.visits[client.id] = sortVisits([...(db.visits[client.id] ?? []), visit]);
    return HttpResponse.json(visit, { status: 201 });
  }),

  http.put("*/api/visits/:visitId", async ({ params, request }) => {
    const visit = findVisit(params.visitId);
    if (!visit) return notFound("Visit");
    Object.assign(
      visit,
      toVisit(
        visit.clientId,
        visit.id,
        (await request.json()) as VisitInput,
        visit.photos,
      ),
    );
    sortVisits(db.visits[visit.clientId]);
    return HttpResponse.json(visit);
  }),

  http.delete("*/api/visits/:visitId", ({ params }) => {
    const visit = findVisit(params.visitId);
    if (!visit) return notFound("Visit");
    db.visits[visit.clientId] = db.visits[visit.clientId].filter(
      (v) => v !== visit,
    );
    // Like the database: the visit's photos stay with the client.
    (db.loosePhotos[visit.clientId] ??= []).push(
      ...visit.photos.map((p) => ({ ...p, visitId: null })),
    );
    return new HttpResponse(null, { status: 204 });
  }),

  http.get("*/api/clients/:clientId/photos", ({ params }) => {
    const client = findClient(params.clientId);
    if (!client) return notFound();
    const photos = client.photoConsent ? allPhotos(client.id) : [];
    return HttpResponse.json(
      [...photos].sort((a, b) => b.takenAt.localeCompare(a.takenAt)),
    );
  }),

  http.post("*/api/clients/:clientId/photos", async ({ params, request }) => {
    const client = findClient(params.clientId);
    if (!client) return notFound();
    if (!client.photoConsent)
      return problem(409, "This client hasn't given photo consent");
    const form = await multipartTextFields(request);
    const visitId = form.visitId || null;
    const photo: Photo = {
      id: newId(),
      visitId,
      kind: form.kind as PhotoKind,
      contentType: "image/svg+xml",
      url: swatchUrl("#a0785a"),
      takenAt: new Date().toISOString(),
    };
    const visit = visitId ? findVisit(visitId) : undefined;
    if (visit) visit.photos.push(photo);
    else (db.loosePhotos[client.id] ??= []).push(photo);
    return HttpResponse.json(photo, { status: 201 });
  }),

  http.delete("*/api/photos/:photoId", ({ params }) => {
    let found = false;
    for (const visits of Object.values(db.visits)) {
      for (const v of visits) {
        const before = v.photos.length;
        v.photos = v.photos.filter((p) => p.id !== params.photoId);
        found ||= v.photos.length < before;
      }
    }
    for (const [clientId, photos] of Object.entries(db.loosePhotos)) {
      db.loosePhotos[clientId] = photos.filter((p) => p.id !== params.photoId);
      found ||= db.loosePhotos[clientId].length < photos.length;
    }
    db.ideas = db.ideas.filter((i) => i.sourcePhotoId !== params.photoId);
    return found ? new HttpResponse(null, { status: 204 }) : notFound("Photo");
  }),

  http.get("*/api/clients/:clientId/recommendations", ({ params }) => {
    const client = findClient(params.clientId);
    if (!client) return notFound();
    return HttpResponse.json(
      db.ideas.filter((i) => i.clientId === client.id).map(advance),
    );
  }),

  http.post(
    "*/api/clients/:clientId/recommendations",
    async ({ params, request }) => {
      const client = findClient(params.clientId);
      if (!client) return notFound();
      if (!client.photoConsent)
        return problem(409, "This client hasn't given photo consent");
      const { photoId, brief } = (await request.json()) as {
        photoId: string;
        brief: string;
      };
      const source = allPhotos(client.id).find((p) => p.id === photoId);
      if (!source) return notFound("Photo");
      const ideas: StyleIdeas = {
        id: newId(),
        clientId: client.id,
        sourcePhotoId: photoId,
        sourcePhotoUrl: source.url,
        brief: brief ?? "",
        model: "mock-advisor",
        status: "PENDING",
        errorMessage: null,
        createdAt: new Date().toISOString(),
        completedAt: null,
        styles: [],
      };
      db.ideas.unshift(ideas);
      return HttpResponse.json(ideas, { status: 202 });
    },
  ),

  http.post("*/api/recommended-styles/:styleId/choose", ({ params }) => {
    const found = findStyle(params.styleId);
    if (!found) return notFound("Style");
    found.ideas.styles.forEach((s) => (s.chosen = s === found.style));
    return HttpResponse.json(found.ideas);
  }),

  http.post("*/api/recommended-styles/:styleId/preview", ({ params }) => {
    const found = findStyle(params.styleId);
    if (!found) return notFound("Style");
    found.style.preview = {
      status: "QUEUED",
      url: null,
      errorMessage: null,
      placeholder: true,
    };
    return HttpResponse.json(found.ideas, { status: 202 });
  }),
];
