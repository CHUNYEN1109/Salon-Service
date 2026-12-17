import { errorMessage } from "../../api/client";
import {
  useChooseStyle,
  useRemakePreview,
  type MaintenanceLevel,
  type StyleIdea,
  type StyleIdeas,
} from "../../api/styleIdeas";
import { buttonPrimary, buttonQuiet } from "../../components/ui";
import { formatDate } from "../clients/format";

const upkeep: Record<MaintenanceLevel, string> = {
  LOW: "Low upkeep",
  MEDIUM: "Medium upkeep",
  HIGH: "High upkeep",
};

/** One style-ideas request: its status, then each suggested style with a preview of the client wearing it. */
export function StyleIdeasResult({
  clientId,
  ideas,
  compact = false,
}: {
  clientId: string;
  ideas: StyleIdeas;
  compact?: boolean;
}) {
  const choose = useChooseStyle(clientId);
  const remake = useRemakePreview(clientId);

  return (
    <section
      aria-label={`Style ideas from ${formatDate(ideas.createdAt)}`}
      className="flex flex-col gap-6"
    >
      {!compact && (
        <div className="flex items-center gap-4">
          {ideas.sourcePhotoUrl && (
            <img
              src={ideas.sourcePhotoUrl}
              alt="Photo the ideas were made from"
              className="block h-20 w-15 rounded-xl object-cover"
            />
          )}
          <div>
            <h2 className="font-display text-3xl leading-tight">
              {formatDate(ideas.createdAt)}
            </h2>
            {ideas.brief && <p className="text-mauve">“{ideas.brief}”</p>}
          </div>
        </div>
      )}

      {ideas.status === "PENDING" && (
        <p role="status" className="rounded-2xl bg-paper px-6 py-5 text-lg">
          Claude is looking at the photo. This usually takes under a minute.
        </p>
      )}
      {ideas.status === "FAILED" && (
        <p
          role="alert"
          className="rounded-2xl bg-paper px-6 py-5 text-lg text-cherry-dark"
        >
          {ideas.errorMessage ?? "The style ideas didn't finish. Ask again."}
        </p>
      )}
      {ideas.status === "COMPLETED" && (
        <>
          <ol className="m-0 grid list-none gap-6 p-0 sm:grid-cols-2 lg:grid-cols-3">
            {ideas.styles.map((style) => (
              <StyleCard
                key={style.id}
                style={style}
                onChoose={() => choose.mutate(style.id)}
                onRemake={() => remake.mutate(style.id)}
                busy={choose.isPending || remake.isPending}
              />
            ))}
          </ol>
          {(choose.isError || remake.isError) && (
            <p role="alert" className="text-cherry-dark">
              {errorMessage(
                choose.error ?? remake.error,
                "Couldn't update the style. Try again.",
              )}
            </p>
          )}
          <p className="text-[15px] text-mauve">
            {ideas.styles.some((s) => s.preview?.placeholder) &&
              "Previews are rough placeholders until an image service is connected. "}
            Ideas by {ideas.model}. Previews are AI-made pictures and may not
            match the real result.
          </p>
        </>
      )}
    </section>
  );
}

function StyleCard({
  style,
  onChoose,
  onRemake,
  busy,
}: {
  style: StyleIdea;
  onChoose: () => void;
  onRemake: () => void;
  busy: boolean;
}) {
  const preview = style.preview;
  return (
    <li
      className={`flex flex-col gap-3 rounded-[22px] p-3 pb-5 ${style.chosen ? "bg-cherry text-white" : "bg-paper"}`}
    >
      {preview?.status === "SUCCEEDED" && preview.url ? (
        <img
          src={preview.url}
          alt={`Preview of the client with a ${style.name}`}
          className="block aspect-[4/3] w-full rounded-2xl bg-blush-deep object-cover sm:aspect-[3/4]"
        />
      ) : (
        <div className="flex aspect-[4/3] w-full sm:aspect-[3/4] flex-col items-center justify-center gap-3 rounded-2xl bg-blush-deep p-4 text-center text-mauve">
          {preview?.status === "FAILED" ? (
            <>
              <span>
                {preview.errorMessage ?? "The preview couldn't be made."}
              </span>
              <button
                type="button"
                onClick={onRemake}
                disabled={busy}
                className={buttonQuiet}
              >
                Try the preview again
              </button>
            </>
          ) : (
            <span role="status">Making preview…</span>
          )}
        </div>
      )}
      <div className="flex flex-col gap-2 px-2">
        <h3 className="font-display text-2xl leading-tight">{style.name}</h3>
        <p
          className={`text-[15px] font-bold ${style.chosen ? "text-white" : "text-mauve"}`}
        >
          {upkeep[style.maintenanceLevel]}
        </p>
        <p className="leading-relaxed">{style.description}</p>
        <p
          className={`leading-relaxed ${style.chosen ? "text-white/90" : "text-mauve"}`}
        >
          {style.rationale}
        </p>
      </div>
      <div className="mt-auto px-2 pt-2">
        {style.chosen ? (
          <p className="font-bold">The client chose this style</p>
        ) : (
          <button
            type="button"
            onClick={onChoose}
            disabled={busy}
            className={buttonPrimary}
          >
            Client chose this
          </button>
        )}
      </div>
    </li>
  );
}
