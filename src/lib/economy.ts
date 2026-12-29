export const SMALL_CAPS_MAP: Record<string, string> = {
  a: 'ᴀ', b: 'ʙ', c: 'ᴄ', d: 'ᴅ', e: 'ᴇ', f: 'ꜰ', g: 'ɢ', h: 'ʜ', i: 'ɪ',
  j: 'ᴊ', k: 'ᴋ', l: 'ʟ', m: 'ᴍ', n: 'ɴ', o: 'ᴏ', p: 'ᴘ', q: 'ǫ', r: 'ʀ',
  s: 'ꜱ', t: 'ᴛ', u: 'ᴜ', v: 'ᴠ', w: 'ᴡ', x: 'x', y: 'ʏ', z: 'ᴢ',
};

export function toSmallCaps(input: string, enabled = true): string {
  if (!enabled) return input;
  let out = '';
  for (const ch of input) {
    const lower = ch.toLowerCase();
    out += SMALL_CAPS_MAP[lower] ?? ch;
  }
  return out;
}

export interface TaxBreakdown {
  gross: number;
  taxPercent: number;
  taxAmount: number;
  net: number;
}

export function calculateDepositTax(gross: number, taxPercent: number): TaxBreakdown {
  const safeGross = Math.max(0, Math.floor(gross));
  const safePct = Math.max(0, Math.min(100, taxPercent));
  const taxAmount = Math.floor((safeGross * safePct) / 100);
  const net = Math.max(0, safeGross - taxAmount);
  return { gross: safeGross, taxPercent: safePct, taxAmount, net };
}

export function autoSplitDenominations(
  amount: number,
  denominations: number[],
): Array<{ value: number; count: number }> {
  if (amount <= 0 || !Number.isFinite(amount)) return [];
  const sorted = [...denominations].filter((d) => d > 0).sort((a, b) => b - a);
  let remaining = Math.floor(amount);
  const out: Array<{ value: number; count: number }> = [];

  for (const denom of sorted) {
    const count = Math.floor(remaining / denom);
    if (count > 0) {
      out.push({ value: denom, count });
      remaining %= denom;
    }
  }
  if (remaining > 0) {
    out.push({ value: remaining, count: 1 });
  }
  return out;
}

export function totalNotesCount(breakdown: Array<{ value: number; count: number }>): number {
  return breakdown.reduce((sum, item) => sum + item.count, 0);
}

export function parseShorthandAmount(raw: string): number | null {
  const cleaned = raw.trim().replaceAll(',', '').toLowerCase();
  if (!cleaned) return null;
  if (/^\d{1,12}$/.test(cleaned)) {
    const n = Number(cleaned);
    return n > 0 && n <= 2_147_483_647 ? n : null;
  }
  const match = /^(\d{1,10}(?:\.\d{1,6})?)([kmbt])$/.exec(cleaned);
  if (!match) return null;
  const num = Number(match[1]);
  const suffix = match[2];
  const mult =
    suffix === 'k' ? 1_000 : suffix === 'm' ? 1_000_000 : suffix === 'b' ? 1_000_000_000 : 1_000_000_000_000;
  const total = num * mult;
  if (!Number.isFinite(total) || total <= 0 || total > 2_147_483_647) return null;
  if (!Number.isInteger(total)) return null;
  return total;
}

export function formatNumber(n: number): string {
  return new Intl.NumberFormat('en-US', { maximumFractionDigits: 2 }).format(n);
}

export function formatNoteIdSeed(seed: number): string {
  const hex = ((seed * 2654435761) >>> 0).toString(16).toUpperCase().padStart(8, '0').slice(0, 8);
  return `FW-${hex.slice(0, 4)}-${hex.slice(4, 8)}`;
}

function parseHexRgb(hex: string): [number, number, number] {
  const clean = hex.replace('#', '');
  if (!/^[0-9a-fA-F]{6}$/.test(clean)) return [255, 255, 255];
  return [
    parseInt(clean.slice(0, 2), 16),
    parseInt(clean.slice(2, 4), 16),
    parseInt(clean.slice(4, 6), 16),
  ];
}

function toHexByte(n: number): string {
  return Math.max(0, Math.min(255, Math.round(n))).toString(16).padStart(2, '0').toUpperCase();
}

export function interpolateHexColors(text: string, startHex: string, endHex: string): Array<{ char: string; color: string }> {
  const chars = Array.from(text);
  if (chars.length === 0) return [];
  const [r1, g1, b1] = parseHexRgb(startHex);
  const [r2, g2, b2] = parseHexRgb(endHex);
  return chars.map((char, idx) => {
    const t = chars.length === 1 ? 0 : idx / (chars.length - 1);
    const color = `#${toHexByte(r1 + (r2 - r1) * t)}${toHexByte(g1 + (g2 - g1) * t)}${toHexByte(b1 + (b2 - b1) * t)}`;
    return { char, color };
  });
}

export function buildStripedDivider(divider: string, colorA: string, colorB: string): Array<{ text: string; color: string }> {
  const chars = Array.from(divider);
  if (chars.length === 0) return [];
  const chunks: Array<{ text: string; color: string }> = [];
  for (let i = 0; i < chars.length; i += 2) {
    const color = Math.floor(i / 2) % 2 === 0 ? colorA : colorB;
    chunks.push({ text: chars.slice(i, i + 2).join(''), color });
  }
  return chunks;
}

export function resolveNoteDisplayName(opts: {
  displayName?: string;
  formattedValue: string;
  currencyName: string;
  typeLabel: string;
  tierLabel: string;
}): string {
  const custom = opts.displayName?.trim();
  if (!custom) return `${opts.currencyName} ${opts.typeLabel}`;
  return custom
    .replaceAll('%value%', opts.formattedValue)
    .replaceAll('%currency%', opts.currencyName)
    .replaceAll('%type%', opts.typeLabel)
    .replaceAll('%label%', opts.tierLabel);
}

export interface DailyRewardSpec {
  day: number;
  aurels: number;
  xp: number;
  milestoneBonus: number;
  isMilestone: boolean;
}

const DEFAULT_DAILY_AURELS = [50, 75, 100, 150, 200, 300, 500];
const DEFAULT_DAILY_XP = [15, 20, 30, 40, 50, 75, 120];

export function getDailyReward(streak: number, milestoneBonus = 250): DailyRewardSpec {
  const safeStreak = Math.max(1, Math.floor(streak));
  const day = ((safeStreak - 1) % 7) + 1;
  const isMilestone = safeStreak % 30 === 0;
  return {
    day,
    aurels: DEFAULT_DAILY_AURELS[day - 1],
    xp: DEFAULT_DAILY_XP[day - 1],
    milestoneBonus: isMilestone ? milestoneBonus : 0,
    isMilestone,
  };
}

export function calculateSellPayout(
  items: Array<{ qty: number; unitPrice: number; countsAsOre?: boolean }>,
): { totalPayout: number; totalItems: number; oresSold: number } {
  let raw = 0;
  let totalItems = 0;
  let oresSold = 0;
  for (const item of items) {
    if (item.qty <= 0 || item.unitPrice <= 0) continue;
    raw += item.qty * item.unitPrice;
    totalItems += Math.floor(item.qty);
    if (item.countsAsOre) oresSold += Math.floor(item.qty);
  }
  return {
    totalPayout: Math.round(raw * 100) / 100,
    totalItems,
    oresSold,
  };
}

export function computeEarnedSpentDelta(tx: {
  source: string;
  reason: string;
  amount: number;
  taxAmount?: number;
  internalTransfer?: boolean;
}): { earnedDelta: number; spentDelta: number } {
  const tax = Math.max(0, tx.taxAmount ?? 0);
  const isInternal =
    Boolean(tx.internalTransfer) ||
    (tx.source.toLowerCase() === 'friendlywallet' &&
      (tx.reason.startsWith('Withdrew ') || tx.reason.startsWith('Redeemed ')));

  if (isInternal) {
    return { earnedDelta: 0, spentDelta: tax };
  }
  if (tx.amount >= 0) {
    return { earnedDelta: tx.amount, spentDelta: 0 };
  }
  return { earnedDelta: 0, spentDelta: Math.abs(tx.amount) };
}

