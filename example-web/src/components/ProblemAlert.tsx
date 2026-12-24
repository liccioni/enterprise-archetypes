import { Alert } from "@mantine/core";
import { ApiError } from "../api/client";

/** Shows what went wrong with an API call (the server's detail, else its title, else the error's message); nothing for none. */
export function ProblemAlert({ error }: { error: unknown }) {
  if (error === null || error === undefined) return null;
  const message =
    error instanceof ApiError
      ? (error.detail ?? error.title ?? error.message)
      : error instanceof Error
        ? error.message
        : String(error);
  return (
    <Alert color="red" role="alert">
      {message}
    </Alert>
  );
}
