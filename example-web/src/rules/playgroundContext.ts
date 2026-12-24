import { createContext, type RefObject, useContext } from "react";
import type { PlaygroundApi } from "./usePlayground";

/** The playground plus whether the Rules page has already opened its first rule set this session. */
export type SharedPlayground = PlaygroundApi & { startedRef: RefObject<boolean> };

export const PlaygroundContext = createContext<SharedPlayground | null>(null);

/** The playground the Rules page edits; it lives above the routes, so leaving /rules keeps the work. */
export function usePlaygroundContext(): SharedPlayground {
  const shared = useContext(PlaygroundContext);
  if (!shared) throw new Error("usePlaygroundContext needs a PlaygroundProvider above it");
  return shared;
}
