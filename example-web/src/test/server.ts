import { setupServer } from "msw/node";

/** The mock API for tests: no handlers by default, each test adds its own with `server.use(...)`. */
export const server = setupServer();
