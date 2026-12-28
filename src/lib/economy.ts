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
