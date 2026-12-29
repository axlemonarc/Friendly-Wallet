import { useMemo, useState } from 'react';
import {
  autoSplitDenominations,
  buildStripedDivider,
  calculateDepositTax,
  formatNumber,
  interpolateHexColors,
  parseShorthandAmount,
  resolveNoteDisplayName,
  toSmallCaps,
  totalNotesCount,
} from '../lib/economy';
import { AUREL_TIERS, XP_TIERS, type BanknoteTier } from '../lib/sampleData';

export function BanknoteShowcase({ smallCaps }: { smallCaps: boolean }) {
  const [currency, setCurrency] = useState<'coins' | 'xp'>('coins');
  const [selectedVal, setSelectedVal] = useState<number>(100);
  const [calcInput, setCalcInput] = useState<string>('1250');

  const tiers = currency === 'coins' ? AUREL_TIERS : XP_TIERS;
  const activeTier: BanknoteTier = tiers.find((t) => t.value === selectedVal) ?? tiers[0];
  const fmt = (s: string) => toSmallCaps(s, smallCaps);

  const parsedCalc = useMemo(() => parseShorthandAmount(calcInput) ?? 0, [calcInput]);
  const split = useMemo(
    () => autoSplitDenominations(parsedCalc, tiers.map((t) => t.value)),
    [parsedCalc, tiers],
  );
  const totalNotes = totalNotesCount(split);
  const tax = calculateDepositTax(activeTier.value, currency === 'coins' ? 15 : 0);

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-white">Banknote Tier Designer</h2>
          <p className="text-sm text-[#B0BEC5]">
            Stackable up to <span className="font-mono text-[#7DF9FF]">64</span> per slot — signed with HMAC-SHA256, with no note ID or issued date cluttering the lore.
          </p>
        </div>
        <div className="flex gap-1.5">
          <button
            onClick={() => {
              setCurrency('coins');
              setSelectedVal(100);
            }}
            className={`rounded-md px-3.5 py-1.5 text-sm font-medium transition ${
              currency === 'coins'
                ? 'bg-[#5CE1FF]/20 text-[#7DF9FF] ring-1 ring-[#5CE1FF]/50'
                : 'bg-[#101A28] text-[#B0BEC5] hover:text-white'
            }`}
          >
            Aurel (8 tiers · 15% tax)
          </button>
          <button
            onClick={() => {
              setCurrency('xp');
              setSelectedVal(30);
            }}
            className={`rounded-md px-3.5 py-1.5 text-sm font-medium transition ${
              currency === 'xp'
                ? 'bg-[#55FF99]/20 text-[#55FF99] ring-1 ring-[#55FF99]/50'
                : 'bg-[#101A28] text-[#B0BEC5] hover:text-white'
            }`}
          >
            Experience (4 tiers · 0% tax)
          </button>
        </div>
      </div>

      {/* Tier Grid + Live Lore Card */}
      <div className="grid gap-6 lg:grid-cols-[1fr_360px]">
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
          {tiers.map((t) => {
            const active = t.value === activeTier.value;
            return (
              <button
                key={t.value}
                onClick={() => setSelectedVal(t.value)}
                style={{
                  background: t.cardBg,
                  borderColor: active ? '#7DF9FF' : t.borderColor,
                }}
                className={`rounded-xl border p-4 text-left transition hover:scale-[1.02] ${
                  active ? 'ring-2 ring-[#7DF9FF]/70' : 'opacity-90 hover:opacity-100'
                }`}
              >
                <div className="font-mono text-xl font-bold" style={{ color: t.textColor }}>
                  {currency === 'coins' ? `$${t.value}` : `${t.value} XP`}
                </div>
                <div
                  className="mt-1 text-xs font-medium"
                  style={{ color: t.value === 500 && currency === 'coins' ? '#1E242B' : t.borderColor }}
                >
                  {t.colorName}
                </div>
                <div
                  className="mt-3 font-mono text-[10px] opacity-80"
                  style={{ color: t.textColor }}
                >
                  CMD +{t.modelDataOffset}
                </div>
              </button>
            );
          })}
        </div>

        {/* Exact Minecraft Lore Preview */}
        {(() => {
          const formattedValue = currency === 'coins' ? `$${activeTier.value}` : `${activeTier.value} XP`;
          const billLabel = resolveNoteDisplayName({
            displayName: activeTier.displayName,
            formattedValue,
            currencyName: currency === 'coins' ? 'Aurel' : 'Experience',
            typeLabel: 'Note',
            tierLabel: activeTier.label,
          });
          const gradChars = interpolateHexColors(formattedValue, activeTier.titleColor, activeTier.titleGradientEnd);
          const stripes = buildStripedDivider(activeTier.divider, activeTier.borderColor, activeTier.accentColor);
          return (
            <div className="rounded-xl border border-[#5CE1FF]/30 bg-[#080D15] p-5 font-mono text-xs leading-relaxed">
              <div className="whitespace-nowrap">
                {stripes.map((s, idx) => (
                  <span key={idx} style={{ color: s.color }}>
                    {s.text}
                  </span>
                ))}
              </div>
              <div className="mt-1 text-sm">
                <span className="font-bold">
                  {gradChars.map((c, idx) => (
                    <span key={idx} style={{ color: c.color }}>
                      {c.char}
                    </span>
                  ))}
                </span>{' '}
                <span style={{ color: activeTier.nameColor }}>{fmt(billLabel)}</span>
              </div>
              <div className="font-bold fw-gradient-text">{fmt('FRIENDLY: NEW ERA')}</div>
              <div className="font-bold" style={{ color: activeTier.nameColor }}>
                {fmt(activeTier.label)}
              </div>
              <div className="text-[#B0BEC5]">{fmt(activeTier.flavor)}</div>
              <div className="mt-3 font-bold">
                <span style={{ color: activeTier.borderColor }}>▌ </span>
                <span className="text-white">{fmt('information')}</span>
              </div>
              <div>
                <span style={{ color: activeTier.titleColor }}>» </span>
                <span className="text-[#B0BEC5]">{fmt('value: ')}</span>
                <span style={{ color: activeTier.titleColor }}>{formattedValue}</span>
              </div>
              <div>
                <span className="text-[#A5F3FF]">» </span>
                <span className="text-[#B0BEC5]">{fmt('issuer: ')}</span>
                <span className="text-[#A5F3FF]">Friendly: New Era</span>
              </div>
              <div>
                <span className="text-[#55FF88]">» </span>
                <span className="text-[#B0BEC5]">{fmt('expires: ')}</span>
                <span className="text-[#55FF88]">Never</span>
              </div>
              {currency === 'coins' ? (
                <div>
                  <span className="text-[#FF6B6B]">» </span>
                  <span className="text-[#B0BEC5]">{fmt('deposit tax: ')}</span>
                  <span className="text-[#FF6B6B]">
                    15% (-${tax.taxAmount} → ${tax.net})
                  </span>
                </div>
              ) : (
                <div>
                  <span className="text-[#55FF88]">» </span>
                  <span className="text-[#B0BEC5]">{fmt('tax: ')}</span>
                  <span className="text-[#55FF88]">0%</span>
                </div>
              )}
              <div className="mt-3">
                <span className="font-bold" style={{ color: activeTier.borderColor }}>
                  {fmt('right-click')}
                </span>
                <span className="text-[#B0BEC5]"> to redeem 1</span>
              </div>
              <div>
                <span className="font-bold" style={{ color: activeTier.titleColor }}>
                  {fmt('shift + right-click')}
                </span>
                <span className="text-[#B0BEC5]"> to redeem stack</span>
              </div>
              <div className="text-[#B0BEC5]">
                {fmt('sneak + left-click')} to split 1
              </div>
              <div className="whitespace-nowrap">
                {stripes.map((s, idx) => (
                  <span key={idx} style={{ color: s.color }}>
                    {s.text}
                  </span>
                ))}
              </div>
            </div>
          );
        })()}
      </div>

      {/* Auto-Split & 15% Tax Simulator */}
      <div className="rounded-xl border border-white/10 bg-[#0D1624] p-5">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <label className="block w-full max-w-xs text-xs font-medium text-[#A5F3FF]">
            Test auto-split withdrawal amount (supports 1k, 2.5k)
            <input
              type="text"
              value={calcInput}
              onChange={(e) => setCalcInput(e.target.value)}
              className="mt-1.5 w-full rounded-md border border-[#5CE1FF]/35 bg-[#08101A] px-3 py-2 font-mono text-sm text-white focus:border-[#7DF9FF] focus:outline-none"
            />
          </label>
          <div className="text-right font-mono text-xs text-[#B0BEC5]">
            Total stackable notes:{' '}
            <span className={totalNotes > 512 ? 'text-[#FF6B6B] font-bold' : 'text-[#55FF88] font-bold'}>
              {totalNotes} / 512 limit
            </span>
          </div>
        </div>

        {parsedCalc > 0 ? (
          <div className="mt-4 flex flex-wrap gap-2">
            {split.map((item) => {
              const t = tiers.find((x) => x.value === item.value) ?? tiers[tiers.length - 1];
              return (
                <div
                  key={item.value}
                  style={{ borderColor: t.borderColor, background: t.cardBg }}
                  className="rounded-lg border px-3 py-2 font-mono text-xs"
                >
                  <span className="font-bold" style={{ color: t.textColor }}>
                    {item.count}× {currency === 'coins' ? `$${formatNumber(item.value)}` : `${formatNumber(item.value)} XP`}
                  </span>
                </div>
              );
            })}
          </div>
        ) : (
          <p className="mt-4 text-xs text-[#FF6B6B]">Enter a whole positive amount (e.g. 1250 or 2.5k).</p>
        )}
      </div>
    </div>
  );
}
