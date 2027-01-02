import { Button, Card, Group, Select, Stack, Table, Text, TextInput, Title } from "@mantine/core";
import { notifications } from "@mantine/notifications";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { addRate, addRateType, convert, endRate, listCurrencies, listRates, listRateTypes } from "../api/money";
import type { ExchangeRateView, NewExchangeRate } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { PageHeader } from "../layout/PageHeader";
import { day } from "../lib/format";
import { formatMoney } from "../lib/money";

/** A date input's day as the instant the API takes: midnight UTC. */
const instant = (date: string) => (date ? `${date}T00:00:00Z` : undefined);

/**
 * A rate as given, rounded half up to at most 6 decimal places: rates are kept to 9, more than a table needs. Done on
 * the digits, never through a floating-point number.
 */
function rateText(rate: string): string {
  const [whole, fraction = ""] = rate.split(".");
  if (fraction.length <= 6) return rate;
  const scaled = BigInt(whole + fraction.slice(0, 6)) + (Number(fraction[6]) >= 5 ? 1n : 0n);
  const digits = scaled.toString().padStart(7, "0");
  const kept = `${digits.slice(0, -6)}.${digits.slice(-6)}`.replace(/\.?0+$/, "");
  return kept;
}

/** A rate's pair and type, as the ending form names it: "GBP→EUR card" or "GBP→USD". */
const pairOf = (r: ExchangeRateView) => `${r.from}→${r.to}${r.type ? ` ${r.type}` : ""}`;

/** The type filter's value for untyped rates; a type's identifier can't be empty, so this can't clash with one. */
const UNTYPED = "";

/** Spreads only the fields that have a value, so the API sees them as absent rather than empty. */
const present = (fields: Record<string, string | undefined>) =>
  Object.fromEntries(Object.entries(fields).filter(([, value]) => value));

function CurrenciesCard() {
  const currencies = useQuery({ queryKey: ["currencies"], queryFn: listCurrencies });
  return (
    <Card withBorder mb="md" component="section" aria-label="Currencies">
      <Title order={3} mb="sm">
        Currencies
      </Title>
      <Table>
        <Table.Thead>
          <Table.Tr>
            <Table.Th>Code</Table.Th>
            <Table.Th>Name</Table.Th>
            <Table.Th>Symbol</Table.Th>
            <Table.Th>Minor unit</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {(currencies.data ?? []).map((c) => (
            <Table.Tr key={c.code}>
              <Table.Td>{c.code}</Table.Td>
              <Table.Td>{c.name}</Table.Td>
              <Table.Td>{c.symbol}</Table.Td>
              <Table.Td>{c.minorUnitSymbol ? `${c.minorUnitSymbol}, ${c.ratio} to the ${c.symbol}` : "none"}</Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
      <ProblemAlert error={currencies.error} />
    </Card>
  );
}

function RateTypesCard() {
  const queryClient = useQueryClient();
  const types = useQuery({ queryKey: ["exchange-rate-types"], queryFn: listRateTypes });
  const [identifier, setIdentifier] = useState("");
  const [description, setDescription] = useState("");
  const add = useMutation({
    mutationFn: () => addRateType({ identifier: identifier.trim(), ...present({ description: description.trim() }) }),
    onSuccess: async () => {
      setIdentifier("");
      setDescription("");
      await queryClient.invalidateQueries({ queryKey: ["exchange-rate-types"] });
      notifications.show({ message: "Rate type added", color: "green" });
    },
  });
  return (
    <Card withBorder mb="md" component="section" aria-label="Rate types">
      <Title order={3} mb="sm">
        Rate types
      </Title>
      <Text size="sm" c="dimmed" mb="xs">
        A rate type names a kind of rate, such as the one a card network applies; a pair can have one rate of each type
        at a time, as well as its untyped rate.
      </Text>
      <Table mb="sm">
        <Table.Tbody>
          {(types.data ?? []).map((t) => (
            <Table.Tr key={t.identifier}>
              <Table.Td>{t.identifier}</Table.Td>
              <Table.Td>{t.description ?? "—"}</Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
      <Group align="end">
        <TextInput label="Identifier" value={identifier} onChange={(e) => setIdentifier(e.currentTarget.value)} />
        <TextInput label="Description" value={description} onChange={(e) => setDescription(e.currentTarget.value)} />
        <Button variant="default" disabled={!identifier.trim() || add.isPending} onClick={() => add.mutate()}>
          Add type
        </Button>
      </Group>
      <ProblemAlert error={add.error ?? types.error} />
    </Card>
  );
}

function RatesCard({ codes, typeIds }: { codes: string[]; typeIds: string[] }) {
  const queryClient = useQueryClient();
  const rates = useQuery({ queryKey: ["exchange-rates"], queryFn: listRates });
  const [from, setFrom] = useState<string | null>(null);
  const [to, setTo] = useState<string | null>(null);
  const [rate, setRate] = useState("");
  const [validFrom, setValidFrom] = useState("");
  const [validTo, setValidTo] = useState("");
  const [type, setType] = useState<string | null>(null);
  const [showFrom, setShowFrom] = useState<string | null>(null);
  const [showTo, setShowTo] = useState<string | null>(null);
  const [showType, setShowType] = useState<string | null>(null);
  const [ending, setEnding] = useState<ExchangeRateView | null>(null);
  const [endsOn, setEndsOn] = useState("");
  const add = useMutation({
    mutationFn: (request: NewExchangeRate) => addRate(request),
    onSuccess: async () => {
      setRate("");
      await queryClient.invalidateQueries({ queryKey: ["exchange-rates"] });
      notifications.show({ message: "Rate added", color: "green" });
    },
  });
  const end = useMutation({
    mutationFn: ({ id, on }: { id: string; on: string }) => endRate(id, instant(on)!),
    onSuccess: async () => {
      setEnding(null);
      setEndsOn("");
      await queryClient.invalidateQueries({ queryKey: ["exchange-rates"] });
      notifications.show({ message: "Rate ended", color: "green" });
    },
  });
  const putOff = () => {
    setEnding(null);
    setEndsOn("");
    end.reset();
  };
  const shown = (rates.data ?? []).filter(
    (r) =>
      (showFrom === null || r.from === showFrom) &&
      (showTo === null || r.to === showTo) &&
      (showType === null || (r.type ?? UNTYPED) === showType),
  );
  return (
    <Card withBorder mb="md" component="section" aria-label="Rates">
      <Title order={3} mb="sm">
        Rates
      </Title>
      <Group align="end" mb="xs">
        <Select
          label="Show from"
          placeholder="Any"
          data={codes}
          value={showFrom}
          onChange={setShowFrom}
          clearable
          w={110}
        />
        <Select label="Show to" placeholder="Any" data={codes} value={showTo} onChange={setShowTo} clearable w={110} />
        <Select
          label="Show type"
          placeholder="Any"
          data={[{ value: UNTYPED, label: "Untyped" }, ...typeIds.map((id) => ({ value: id, label: id }))]}
          value={showType}
          onChange={setShowType}
          clearable
          w={140}
        />
        <Button
          variant="subtle"
          disabled={showFrom === null && showTo === null && showType === null}
          onClick={() => {
            setShowFrom(null);
            setShowTo(null);
            setShowType(null);
          }}
        >
          Show all rates
        </Button>
      </Group>
      <Table mb="sm">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>From</Table.Th>
            <Table.Th>To</Table.Th>
            <Table.Th>Rate</Table.Th>
            <Table.Th>Valid</Table.Th>
            <Table.Th>Type</Table.Th>
            <Table.Th />
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {shown.map((r) => (
            <Table.Tr key={r.id ?? `${r.from}-${r.to}-${r.type}-${r.validFrom}`}>
              <Table.Td>{r.from}</Table.Td>
              <Table.Td>{r.to}</Table.Td>
              <Table.Td title={r.rate}>{rateText(r.rate)}</Table.Td>
              <Table.Td>
                {r.validFrom ? day(r.validFrom) : "…"} to {r.validTo ? day(r.validTo) : "…"}
              </Table.Td>
              <Table.Td>{r.type ?? "Untyped"}</Table.Td>
              <Table.Td>
                {r.id && (
                  <Button
                    size="compact-sm"
                    variant="subtle"
                    onClick={() => {
                      end.reset();
                      setEndsOn("");
                      setEnding(r);
                    }}
                  >
                    End
                  </Button>
                )}
              </Table.Td>
            </Table.Tr>
          ))}
          {rates.data && shown.length === 0 && (
            <Table.Tr>
              <Table.Td colSpan={6}>
                <Text c="dimmed" size="sm">
                  No rates match
                </Text>
              </Table.Td>
            </Table.Tr>
          )}
        </Table.Tbody>
      </Table>
      {ending && (
        <Group align="end" mb="sm" role="group" aria-label={`End the ${pairOf(ending)} rate`}>
          <TextInput
            label="Ends on"
            description={`The first day the ${pairOf(ending)} rate no longer applies`}
            type="date"
            value={endsOn}
            onChange={(e) => setEndsOn(e.currentTarget.value)}
          />
          <Button
            variant="default"
            disabled={!endsOn || end.isPending}
            onClick={() => end.mutate({ id: ending.id!, on: endsOn })}
          >
            End rate
          </Button>
          <Button variant="subtle" onClick={putOff}>
            Cancel
          </Button>
        </Group>
      )}
      <Group align="end">
        <Select label="From" data={codes} value={from} onChange={setFrom} w={100} />
        <Select label="To" data={codes} value={to} onChange={setTo} w={100} />
        <TextInput label="Rate" value={rate} onChange={(e) => setRate(e.currentTarget.value)} w={100} />
        <TextInput
          label="Valid from"
          type="date"
          value={validFrom}
          onChange={(e) => setValidFrom(e.currentTarget.value)}
        />
        <TextInput
          label="Valid to"
          description="Leave empty for no end yet; End sets one later"
          type="date"
          value={validTo}
          onChange={(e) => setValidTo(e.currentTarget.value)}
        />
        <Select label="Type" placeholder="Untyped" data={typeIds} value={type} onChange={setType} clearable w={140} />
        <Button
          variant="default"
          disabled={!from || !to || !rate.trim() || add.isPending}
          onClick={() =>
            add.mutate({
              from: from!,
              to: to!,
              rate: rate.trim(),
              ...present({ validFrom: instant(validFrom), validTo: instant(validTo), type: type ?? undefined }),
            })
          }
        >
          Add rate
        </Button>
      </Group>
      <ProblemAlert error={end.error ?? add.error ?? rates.error} />
    </Card>
  );
}

function ConvertCard({ codes, typeIds }: { codes: string[]; typeIds: string[] }) {
  const [amount, setAmount] = useState("");
  const [from, setFrom] = useState<string | null>(null);
  const [to, setTo] = useState<string | null>(null);
  const [on, setOn] = useState("");
  const [type, setType] = useState<string | null>(null);
  const request = { amount: amount.trim(), from: from!, to: to!, at: instant(on), type: type ?? undefined };
  const run = useMutation({ mutationFn: convert });
  // a result or error is shown only while the inputs are still the ones it was run for
  const current = JSON.stringify(run.variables) === JSON.stringify(request);
  const result = current ? run.data : undefined;
  return (
    <Card withBorder mb="md" component="section" aria-label="Convert">
      <Title order={3} mb="sm">
        Convert
      </Title>
      <Stack gap="xs">
        <Group align="end">
          <TextInput label="Amount" value={amount} onChange={(e) => setAmount(e.currentTarget.value)} w={120} />
          <Select label="From" data={codes} value={from} onChange={setFrom} w={100} />
          <Select label="To" data={codes} value={to} onChange={setTo} w={100} />
          <TextInput label="On" type="date" value={on} onChange={(e) => setOn(e.currentTarget.value)} />
          <Select label="Type" placeholder="Untyped" data={typeIds} value={type} onChange={setType} clearable w={140} />
          <Button
            variant="default"
            disabled={!amount.trim() || !from || !to || run.isPending}
            onClick={() => run.mutate(request)}
          >
            Convert
          </Button>
        </Group>
        {result && (
          <Text>
            {formatMoney(result.amount)} = {formatMoney(result.converted)} at {result.rate.rate}
          </Text>
        )}
        <ProblemAlert error={current ? run.error : null} />
      </Stack>
    </Card>
  );
}

/**
 * The money tools (Phase 18a, §11.8): the currencies the app knows, rate types, exchange rates with when they apply,
 * and a converter that uses the rate valid on a day. A pair can't have two rates of the same type at once; the
 * library's refusal is shown as is.
 */
export function ExchangeRatesPage() {
  const currencies = useQuery({ queryKey: ["currencies"], queryFn: listCurrencies });
  const types = useQuery({ queryKey: ["exchange-rate-types"], queryFn: listRateTypes });
  const codes = (currencies.data ?? []).map((c) => c.code);
  const typeIds = (types.data ?? []).map((t) => t.identifier);
  return (
    <>
      <PageHeader title="Exchange rates" subtitle="Currencies, rates and conversions at the rate valid on a day" />
      <CurrenciesCard />
      <RatesCard codes={codes} typeIds={typeIds} />
      <ConvertCard codes={codes} typeIds={typeIds} />
      <RateTypesCard />
    </>
  );
}
