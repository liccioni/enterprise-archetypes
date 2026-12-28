import { Button, Card, Group, Select, Stack, Table, Text, TextInput, Title } from "@mantine/core";
import { notifications } from "@mantine/notifications";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { addRate, addRateType, convert, listCurrencies, listRates, listRateTypes } from "../api/money";
import type { ConversionView, NewExchangeRate } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { PageHeader } from "../layout/PageHeader";
import { day } from "../lib/format";
import { formatMoney } from "../lib/money";

/** A date input's day as the instant the API takes: midnight UTC. */
const instant = (date: string) => (date ? `${date}T00:00:00Z` : undefined);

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
  const add = useMutation({
    mutationFn: (request: NewExchangeRate) => addRate(request),
    onSuccess: async () => {
      setRate("");
      await queryClient.invalidateQueries({ queryKey: ["exchange-rates"] });
      notifications.show({ message: "Rate added", color: "green" });
    },
  });
  return (
    <Card withBorder mb="md" component="section" aria-label="Rates">
      <Title order={3} mb="sm">
        Rates
      </Title>
      <Table mb="sm">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>From</Table.Th>
            <Table.Th>To</Table.Th>
            <Table.Th>Rate</Table.Th>
            <Table.Th>Valid</Table.Th>
            <Table.Th>Type</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {(rates.data ?? []).map((r) => (
            <Table.Tr key={`${r.from}-${r.to}-${r.type}-${r.validFrom}`}>
              <Table.Td>{r.from}</Table.Td>
              <Table.Td>{r.to}</Table.Td>
              <Table.Td>{r.rate}</Table.Td>
              <Table.Td>
                {r.validFrom ? day(r.validFrom) : "…"} to {r.validTo ? day(r.validTo) : "…"}
              </Table.Td>
              <Table.Td>{r.type ?? "Untyped"}</Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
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
          description="A rate with no end would block every later rate for the pair"
          required
          type="date"
          value={validTo}
          onChange={(e) => setValidTo(e.currentTarget.value)}
        />
        <Select label="Type" placeholder="Untyped" data={typeIds} value={type} onChange={setType} clearable w={140} />
        <Button
          variant="default"
          disabled={!from || !to || !rate.trim() || !validTo || add.isPending}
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
      <ProblemAlert error={add.error ?? rates.error} />
    </Card>
  );
}

function ConvertCard({ codes, typeIds }: { codes: string[]; typeIds: string[] }) {
  const [amount, setAmount] = useState("");
  const [from, setFrom] = useState<string | null>(null);
  const [to, setTo] = useState<string | null>(null);
  const [on, setOn] = useState("");
  const [type, setType] = useState<string | null>(null);
  const [result, setResult] = useState<ConversionView | null>(null);
  const run = useMutation({
    mutationFn: () =>
      convert({ amount: amount.trim(), from: from!, to: to!, at: instant(on), type: type ?? undefined }),
    onSuccess: setResult,
    onError: () => setResult(null),
  });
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
            onClick={() => run.mutate()}
          >
            Convert
          </Button>
        </Group>
        {result && (
          <Text>
            {formatMoney(result.amount)} = {formatMoney(result.converted)} at {result.rate.rate}
          </Text>
        )}
        <ProblemAlert error={run.error} />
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
