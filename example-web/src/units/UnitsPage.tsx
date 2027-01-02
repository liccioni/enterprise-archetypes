import { Autocomplete, Button, Card, Group, Select, Stack, Table, Text, TextInput, Title } from "@mantine/core";
import { useDebouncedValue } from "@mantine/hooks";
import { notifications } from "@mantine/notifications";
import { useMutation, useQueries, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import {
  addConversion,
  addUnit,
  convertQuantity,
  costPerUnit,
  describeUnit,
  listConversions,
  listUnits,
  round,
} from "../api/units";
import { ApiError } from "../api/client";
import { listCurrencies } from "../api/money";
import { ProblemAlert } from "../components/ProblemAlert";
import { PageHeader } from "../layout/PageHeader";

/** Spreads only the fields that have a value, so the API sees them as absent rather than empty. */
const present = (fields: Record<string, string | undefined>) =>
  Object.fromEntries(Object.entries(fields).filter(([, value]) => value));

function UnitsCard() {
  const queryClient = useQueryClient();
  const units = useQuery({ queryKey: ["units"], queryFn: listUnits });
  const [name, setName] = useState("");
  const [symbol, setSymbol] = useState("");
  const [definition, setDefinition] = useState("");
  const add = useMutation({
    mutationFn: () =>
      addUnit({ name: name.trim(), symbol: symbol.trim(), ...present({ definition: definition.trim() }) }),
    onSuccess: async () => {
      setName("");
      setSymbol("");
      setDefinition("");
      await queryClient.invalidateQueries({ queryKey: ["units"] });
      notifications.show({ message: "Unit added", color: "green" });
    },
  });
  return (
    <Card withBorder mb="md" component="section" aria-label="Units">
      <Title order={3} mb="sm">
        Units
      </Title>
      <Table mb="sm">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>Symbol</Table.Th>
            <Table.Th>Name</Table.Th>
            <Table.Th>Definition</Table.Th>
            <Table.Th>System</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {(units.data ?? []).map((u) => (
            <Table.Tr key={u.symbol}>
              <Table.Td>
                <code>{u.symbol}</code>
              </Table.Td>
              <Table.Td>{u.name}</Table.Td>
              <Table.Td>{u.definition ?? "—"}</Table.Td>
              <Table.Td>{u.system ?? "added"}</Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
      <Group align="end">
        <TextInput label="Name" required value={name} onChange={(e) => setName(e.currentTarget.value)} />
        <TextInput label="Symbol" required value={symbol} onChange={(e) => setSymbol(e.currentTarget.value)} w={100} />
        <TextInput label="Definition" value={definition} onChange={(e) => setDefinition(e.currentTarget.value)} />
        <Button
          variant="default"
          disabled={!name.trim() || !symbol.trim() || add.isPending}
          onClick={() => add.mutate()}
        >
          Add unit
        </Button>
      </Group>
      <ProblemAlert error={add.error ?? units.error} />
    </Card>
  );
}

function DerivedCard() {
  const [reference, setReference] = useState("");
  const describe = useMutation({ mutationFn: () => describeUnit(reference.trim()) });
  const unit = describe.data;
  return (
    <Card withBorder mb="md" component="section" aria-label="Derived units">
      <Title order={3} mb="sm">
        Derived units
      </Title>
      <Text size="sm" c="dimmed" mb="xs">
        A derived unit is a product of base units with powers: write symbols separated by spaces or *, with ^ for a
        power and everything after a / divided, e.g. <code>m^2</code>, <code>m/s</code> or <code>kg*m/s^2</code>.
      </Text>
      <Stack gap="xs">
        <Group align="end">
          <TextInput label="Unit" value={reference} onChange={(e) => setReference(e.currentTarget.value)} />
          <Button
            variant="default"
            disabled={!reference.trim() || describe.isPending}
            onClick={() => describe.mutate()}
          >
            Describe
          </Button>
        </Group>
        {unit && !describe.isError && (
          <Text>
            <strong>{unit.display}</strong>: {unit.name}
            {unit.system ? ` (${unit.system})` : ""}, written <code>{unit.symbol}</code>
          </Text>
        )}
        <ProblemAlert error={describe.error} />
      </Stack>
    </Card>
  );
}

function ConversionsCard({ symbols }: { symbols: string[] }) {
  const queryClient = useQueryClient();
  const conversions = useQuery({ queryKey: ["unit-conversions"], queryFn: listConversions });
  const [source, setSource] = useState("");
  const [target, setTarget] = useState("");
  const [factor, setFactor] = useState("");
  const add = useMutation({
    mutationFn: () => addConversion({ source: source.trim(), target: target.trim(), factor: factor.trim() }),
    onSuccess: async () => {
      setFactor("");
      await queryClient.invalidateQueries({ queryKey: ["unit-conversions"] });
      notifications.show({ message: "Conversion added", color: "green" });
    },
  });
  return (
    <Card withBorder mb="md" component="section" aria-label="Conversions">
      <Title order={3} mb="sm">
        Conversions
      </Title>
      <Text size="sm" c="dimmed" mb="xs">
        A quantity converts only along a conversion given for its pair: the library neither chains conversions nor
        inverts them, so cm → m and m → cm are two conversions. Pick a unit or type a derived one, e.g. <code>m^2</code>
        .
      </Text>
      <Table mb="sm">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>From</Table.Th>
            <Table.Th>To</Table.Th>
            <Table.Th>Multiply by</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {(conversions.data ?? []).map((c) => (
            <Table.Tr key={JSON.stringify([c.source.symbol, c.target.symbol])}>
              <Table.Td>{c.source.symbol}</Table.Td>
              <Table.Td>{c.target.symbol}</Table.Td>
              <Table.Td>{c.factor}</Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
      <Group align="end">
        <Autocomplete label="From" required data={symbols} value={source} onChange={setSource} w={140} />
        <Autocomplete label="To" required data={symbols} value={target} onChange={setTarget} w={140} />
        <TextInput label="Factor" required value={factor} onChange={(e) => setFactor(e.currentTarget.value)} w={120} />
        <Button
          variant="default"
          disabled={!source.trim() || !target.trim() || !factor.trim() || add.isPending}
          onClick={() => add.mutate()}
        >
          Add conversion
        </Button>
      </Group>
      <ProblemAlert error={add.error ?? conversions.error} />
    </Card>
  );
}

function ConvertCard({ symbols }: { symbols: string[] }) {
  const [amount, setAmount] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const run = useMutation({
    mutationFn: () => convertQuantity({ amount: amount.trim(), from: from.trim(), to: to.trim() }),
  });
  const r = run.data;
  return (
    <Card withBorder mb="md" component="section" aria-label="Convert">
      <Title order={3} mb="sm">
        Convert
      </Title>
      <Stack gap="xs">
        <Group align="end">
          <TextInput label="Amount" value={amount} onChange={(e) => setAmount(e.currentTarget.value)} w={120} />
          <Autocomplete label="From" data={symbols} value={from} onChange={setFrom} w={140} />
          <Autocomplete label="To" data={symbols} value={to} onChange={setTo} w={140} />
          <Button
            variant="default"
            disabled={!amount.trim() || !from.trim() || !to.trim() || run.isPending}
            onClick={() => run.mutate()}
          >
            Convert
          </Button>
        </Group>
        {r && !run.isError && (
          <Text>
            {r.quantity.amount} {r.quantity.unit} = {r.converted.amount} {r.converted.unit} (× {r.factor})
          </Text>
        )}
        <ProblemAlert error={run.error} />
      </Stack>
    </Card>
  );
}

/** The seven strategies (§10.10.3, Table 10.8), each with what it needs and what it does. */
const STRATEGIES: { strategy: string; needs: "digits" | "roundingDigit" | "step"; does: string }[] = [
  { strategy: "ROUND_UP", needs: "digits", does: "away from zero, to the digits" },
  { strategy: "ROUND_DOWN", needs: "digits", does: "towards zero (truncation), to the digits" },
  {
    strategy: "ROUND",
    needs: "roundingDigit",
    does: "away from zero if the first discarded digit is at least the rounding digit, otherwise towards zero",
  },
  { strategy: "ROUND_UP_BY_STEP", needs: "step", does: "away from zero, to a multiple of the step" },
  { strategy: "ROUND_DOWN_BY_STEP", needs: "step", does: "towards zero, to a multiple of the step" },
  { strategy: "ROUND_TOWARDS_POSITIVE", needs: "digits", does: "up for positive numbers, down for negative (ceiling)" },
  { strategy: "ROUND_TOWARDS_NEGATIVE", needs: "digits", does: "down for positive numbers, up for negative (floor)" },
];

/** How long the Rounding card waits after the last keystroke before it asks again. */
const DEBOUNCE = 300;

/** What went wrong with an API call, as the server said it. */
const reason = (error: unknown) =>
  error instanceof ApiError ? (error.detail ?? error.title ?? error.message) : String(error);

function RoundingCard() {
  const [typedAmount, setAmount] = useState("31.725");
  const [typedDigits, setDigits] = useState("2");
  const [typedRoundingDigit, setRoundingDigit] = useState("5");
  const [typedStep, setStep] = useState("0.05");
  // Seven queries per change, so only once typing stops.
  const [amount] = useDebouncedValue(typedAmount, DEBOUNCE);
  const [digits] = useDebouncedValue(typedDigits, DEBOUNCE);
  const [roundingDigit] = useDebouncedValue(typedRoundingDigit, DEBOUNCE);
  const [step] = useDebouncedValue(typedStep, DEBOUNCE);
  const params = (s: (typeof STRATEGIES)[number]) =>
    s.needs === "step"
      ? { amount, strategy: s.strategy, step }
      : s.needs === "roundingDigit"
        ? { amount, strategy: s.strategy, digits, roundingDigit }
        : { amount, strategy: s.strategy, digits };
  const results = useQueries({
    queries: STRATEGIES.map((s) => ({
      queryKey: ["rounding", params(s)],
      queryFn: () => round(params(s)),
      enabled: amount.trim() !== "",
    })),
  });
  return (
    <Card withBorder mb="md" component="section" aria-label="Rounding">
      <Title order={3} mb="sm">
        Rounding
      </Title>
      <Group align="end" mb="sm">
        <TextInput
          label="Amount to round"
          value={typedAmount}
          onChange={(e) => setAmount(e.currentTarget.value)}
          w={140}
        />
        <TextInput label="Digits" value={typedDigits} onChange={(e) => setDigits(e.currentTarget.value)} w={80} />
        <TextInput
          label="Rounding digit"
          value={typedRoundingDigit}
          onChange={(e) => setRoundingDigit(e.currentTarget.value)}
          w={120}
        />
        <TextInput label="Step" value={typedStep} onChange={(e) => setStep(e.currentTarget.value)} w={100} />
      </Group>
      <Table>
        <Table.Thead>
          <Table.Tr>
            <Table.Th>Strategy</Table.Th>
            <Table.Th>Rounded</Table.Th>
            <Table.Th>What it does</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {STRATEGIES.map((s, i) => (
            <Table.Tr key={s.strategy}>
              <Table.Td>
                <code>{s.strategy}</code>
              </Table.Td>
              <Table.Td>
                {results[i].data?.rounded ?? (results[i].isError ? `can't round: ${reason(results[i].error)}` : "…")}
              </Table.Td>
              <Table.Td>{s.does}</Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
    </Card>
  );
}

function CostPerUnitCard() {
  const currencies = useQuery({ queryKey: ["currencies"], queryFn: listCurrencies });
  const [amount, setAmount] = useState("");
  const [currency, setCurrency] = useState<string | null>("GBP");
  const [quantity, setQuantity] = useState("");
  const [unit, setUnit] = useState("");
  const run = useMutation({ mutationFn: costPerUnit });
  // A result stays only as long as the inputs it answers.
  const edit =
    <T,>(set: (value: T) => void) =>
    (value: T) => {
      set(value);
      run.reset();
    };
  const asked = run.variables;
  return (
    <Card withBorder mb="md" component="section" aria-label="Cost per unit">
      <Title order={3} mb="sm">
        Cost per unit
      </Title>
      <Stack gap="xs">
        <Group align="end">
          <TextInput label="Amount" value={amount} onChange={(e) => edit(setAmount)(e.currentTarget.value)} w={120} />
          <Select
            label="Currency"
            data={(currencies.data ?? []).map((c) => c.code)}
            value={currency}
            onChange={edit(setCurrency)}
            w={100}
          />
          <TextInput
            label="Quantity"
            value={quantity}
            onChange={(e) => edit(setQuantity)(e.currentTarget.value)}
            w={100}
          />
          <TextInput label="Unit" value={unit} onChange={(e) => edit(setUnit)(e.currentTarget.value)} w={140} />
          <Button
            variant="default"
            disabled={!amount.trim() || !quantity.trim() || !unit.trim() || !currency || run.isPending}
            onClick={() =>
              run.mutate({ amount: amount.trim(), currency: currency!, quantity: quantity.trim(), unit: unit.trim() })
            }
          >
            Divide
          </Button>
        </Group>
        {run.data && asked && (
          <Text>
            {asked.amount} {asked.currency} ÷ {asked.quantity} {asked.unit} = {run.data.text}
          </Text>
        )}
        <ProblemAlert error={run.error ?? currencies.error} />
      </Stack>
    </Card>
  );
}

/**
 * The quantity tools (Phase 18b, ch 10): the units the app knows, derived units as the library spells them, standard
 * conversions and converting a quantity, the seven rounding strategies side by side, and money divided by a quantity.
 */
export function UnitsPage() {
  const units = useQuery({ queryKey: ["units"], queryFn: listUnits });
  const symbols = (units.data ?? []).map((u) => u.symbol);
  return (
    <>
      <PageHeader title="Units" subtitle="Units, conversions, rounding and cost per unit" />
      <UnitsCard />
      <ConversionsCard symbols={symbols} />
      <ConvertCard symbols={symbols} />
      <RoundingCard />
      <CostPerUnitCard />
      <DerivedCard />
    </>
  );
}
