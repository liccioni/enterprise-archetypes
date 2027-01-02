import { Text, VisuallyHidden } from "@mantine/core";
import { day } from "../lib/format";
import type { IsoDate, ReadingPoint } from "./api";

const WIDTH = 640;
const HEIGHT = 200;
const LEFT = 44;
const RIGHT = 16;
const TOP = 12;
const BOTTOM = 26;
const DANGER = "var(--mantine-color-red-6)";
const FINE = "var(--mantine-color-blue-6)";
const MS_PER_DAY = 86_400_000;

const dayNumber = (date: IsoDate) => Date.parse(`${date}T00:00:00Z`) / MS_PER_DAY;

/**
 * A small line chart of readings: dates on x (spaced by the days between them), values on y, a dashed line at `limit`
 * when given and the readings above it in the danger colour. Screen readers get `label` and a table of the values.
 */
export function ReadingsChart({
  points,
  limit,
  label = "readings",
}: {
  points: ReadingPoint[];
  limit?: number;
  label?: string;
}) {
  if (points.length === 0) {
    return (
      <Text c="dimmed" size="sm">
        No {label} yet
      </Text>
    );
  }
  const above = (value: number) => limit !== undefined && value > limit;

  const days = points.map((p) => dayNumber(p.date));
  const firstDay = Math.min(...days);
  const daySpan = Math.max(...days) - firstDay;
  const x = (date: IsoDate) =>
    daySpan === 0
      ? LEFT + (WIDTH - LEFT - RIGHT) / 2
      : LEFT + ((dayNumber(date) - firstDay) / daySpan) * (WIDTH - LEFT - RIGHT);

  const values = points.map((p) => p.value).concat(limit === undefined ? [] : [limit]);
  let low = Math.min(...values);
  let high = Math.max(...values);
  const pad = high === low ? 1 : (high - low) * 0.1;
  low -= pad;
  high += pad;
  const y = (value: number) => TOP + ((high - value) / (high - low)) * (HEIGHT - TOP - BOTTOM);

  const line = points.map((p, i) => `${i === 0 ? "M" : "L"}${x(p.date)},${y(p.value)}`).join(" ");
  const first = points[0];
  const last = points[points.length - 1];
  return (
    <>
      <svg
        role="img"
        aria-label={label}
        viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
        width="100%"
        style={{ maxWidth: WIDTH, display: "block" }}
      >
        <line
          x1={LEFT}
          x2={LEFT}
          y1={TOP}
          y2={HEIGHT - BOTTOM}
          stroke="var(--mantine-color-default-border)"
          strokeWidth={1}
        />
        <line
          x1={LEFT}
          x2={WIDTH - RIGHT}
          y1={HEIGHT - BOTTOM}
          y2={HEIGHT - BOTTOM}
          stroke="var(--mantine-color-default-border)"
          strokeWidth={1}
        />
        <text x={LEFT - 6} y={TOP + 4} textAnchor="end" fontSize={11} fill="var(--mantine-color-dimmed)">
          {Math.round(high)}
        </text>
        <text x={LEFT - 6} y={HEIGHT - BOTTOM} textAnchor="end" fontSize={11} fill="var(--mantine-color-dimmed)">
          {Math.round(low)}
        </text>
        <text x={x(first.date)} y={HEIGHT - 8} textAnchor="start" fontSize={11} fill="var(--mantine-color-dimmed)">
          {day(first.date)}
        </text>
        {last !== first && (
          <text x={x(last.date)} y={HEIGHT - 8} textAnchor="end" fontSize={11} fill="var(--mantine-color-dimmed)">
            {day(last.date)}
          </text>
        )}
        {limit !== undefined && (
          <>
            <line
              data-limit={limit}
              x1={LEFT}
              x2={WIDTH - RIGHT}
              y1={y(limit)}
              y2={y(limit)}
              stroke={DANGER}
              strokeWidth={1}
              strokeDasharray="6 4"
            />
            <text x={WIDTH - RIGHT} y={y(limit) - 4} textAnchor="end" fontSize={11} fill={DANGER}>
              limit {limit}
            </text>
          </>
        )}
        <path d={line} fill="none" stroke={FINE} strokeWidth={1.5} />
        {points.map((p, i) => (
          <circle
            key={`${p.date}-${i}`}
            cx={x(p.date)}
            cy={y(p.value)}
            r={4}
            fill={above(p.value) ? DANGER : FINE}
            data-above={above(p.value)}
          >
            <title>{`${day(p.date)}: ${p.value}`}</title>
          </circle>
        ))}
      </svg>
      <VisuallyHidden>
        <table>
          <caption>{label}</caption>
          <thead>
            <tr>
              <th>Date</th>
              <th>Value</th>
              {limit !== undefined && <th>Against the limit of {limit}</th>}
            </tr>
          </thead>
          <tbody>
            {points.map((p, i) => (
              <tr key={`${p.date}-${i}`}>
                <td>{day(p.date)}</td>
                <td>{p.value}</td>
                {limit !== undefined && <td>{above(p.value) ? "above the limit" : "within the limit"}</td>}
              </tr>
            ))}
          </tbody>
        </table>
      </VisuallyHidden>
    </>
  );
}
