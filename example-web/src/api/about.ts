import { getJson } from "./client";
import type { About } from "./types";

export const getAbout = () => getJson<About>("/api/about");
