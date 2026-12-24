import { type ReactNode, useRef } from "react";
import { PlaygroundContext } from "./playgroundContext";
import { usePlayground } from "./usePlayground";

/** Holds one rule playground for the whole app session. */
export function PlaygroundProvider({ children }: { children: ReactNode }) {
  const playground = usePlayground();
  const startedRef = useRef(false);
  return <PlaygroundContext.Provider value={{ ...playground, startedRef }}>{children}</PlaygroundContext.Provider>;
}
