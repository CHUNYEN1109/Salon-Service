import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiGet, apiSend } from "./client";

/* AI style ideas: Claude suggests styles from a client photo; previews are made in the background. */

export type MaintenanceLevel = "LOW" | "MEDIUM" | "HIGH";
export type PreviewStatus = "QUEUED" | "RUNNING" | "SUCCEEDED" | "FAILED";

export type StyleIdea = {
  id: string;
  position: number;
  name: string;
  description: string;
  rationale: string;
  maintenanceLevel: MaintenanceLevel;
  chosen: boolean;
  /** Null until a preview is queued. `url` is set once it SUCCEEDED; `placeholder` means the offline stand-in made it. */
  preview: {
    status: PreviewStatus;
    url: string | null;
    errorMessage: string | null;
    placeholder: boolean;
  } | null;
};

export type StyleIdeas = {
  id: string;
  clientId: string;
  sourcePhotoId: string;
  sourcePhotoUrl: string | null;
  brief: string;
  model: string;
  status: "PENDING" | "COMPLETED" | "FAILED";
  errorMessage: string | null;
  createdAt: string;
  completedAt: string | null;
  styles: StyleIdea[];
};

const enc = encodeURIComponent;

/** Still being worked on, so worth polling. */
export function inProgress(ideas: StyleIdeas) {
  return (
    ideas.status === "PENDING" ||
    ideas.styles.some(
      (s) => s.preview?.status === "QUEUED" || s.preview?.status === "RUNNING",
    )
  );
}

/** The client's recent style-idea requests, newest first; polls while any is in progress. */
export function useStyleIdeas(
  clientId: string,
  pollMs = import.meta.env.MODE === "test" ? 20 : 2000,
) {
  return useQuery({
    queryKey: ["recommendations", clientId],
    queryFn: () =>
      apiGet<StyleIdeas[]>(`/api/clients/${enc(clientId)}/recommendations`),
    refetchInterval: (query) =>
      query.state.data?.some(inProgress) ? pollMs : false,
  });
}

function useRefresh(clientId: string) {
  const queryClient = useQueryClient();
  return () =>
    queryClient.invalidateQueries({ queryKey: ["recommendations", clientId] });
}

export function useRequestStyleIdeas(clientId: string) {
  const refresh = useRefresh(clientId);
  return useMutation({
    mutationFn: (input: { photoId: string; brief: string }) =>
      apiSend<StyleIdeas>(
        "POST",
        `/api/clients/${enc(clientId)}/recommendations`,
        input,
      ),
    onSuccess: refresh,
  });
}

export function useChooseStyle(clientId: string) {
  const refresh = useRefresh(clientId);
  return useMutation({
    mutationFn: (styleId: string) =>
      apiSend<StyleIdeas>(
        "POST",
        `/api/recommended-styles/${enc(styleId)}/choose`,
      ),
    onSuccess: refresh,
  });
}

export function useRemakePreview(clientId: string) {
  const refresh = useRefresh(clientId);
  return useMutation({
    mutationFn: (styleId: string) =>
      apiSend<StyleIdeas>(
        "POST",
        `/api/recommended-styles/${enc(styleId)}/preview`,
      ),
    onSuccess: refresh,
  });
}
