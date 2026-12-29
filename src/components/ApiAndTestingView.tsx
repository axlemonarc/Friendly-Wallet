import { useState } from 'react';
import { Check, Copy } from 'lucide-react';
import { API_FILE_CONTENT, PRIMESELLER_BRIDGE_CONTENT } from '../lib/projectFiles';
import { TEST_STEPS } from '../lib/sampleData';

const PROMPT_EXAMPLE = `// Paste this into your other plugin update prompts:
import com.friendlywallet.api.FriendlyWalletAPI;

FriendlyWalletAPI.tag(player.getUniqueId(), "PrimeSeller", "Sold " + amount + "x " + material.name());
try {
    // existing Vault or ExcellentEconomy deposit/withdraw call here
    economy.depositPlayer(player, payout);
    // optional profile stats:
    FriendlyWalletAPI.recordSale(player.getUniqueId(), material.name(), amount, payout);
} finally {
    FriendlyWalletAPI.clearTag(player.getUniqueId());
}`;

function CopyBlock({ title, code }: { title: string; code: string }) {
  const [copied, setCopied] = useState(false);
  return (
    <div className="overflow-hidden rounded-xl border border-white/10 bg-[#070C14]">
      <div className="flex items-center justify-between border-b border-white/10 bg-[#0D1624] px-4 py-2.5">
        <span className="text-xs font-semibold text-white">{title}</span>
        <button
          onClick={async () => {
            await navigator.clipboard.writeText(code);
            setCopied(true);
            setTimeout(() => setCopied(false), 1600);
          }}
          className="inline-flex items-center gap-1.5 rounded-md border border-white/10 bg-white/5 px-2.5 py-1 text-xs text-white hover:bg-white/10"
        >
          {copied ? <Check className="h-3.5 w-3.5 text-[#55FF88]" /> : <Copy className="h-3.5 w-3.5" />}
          {copied ? 'Copied' : 'Copy'}
        </button>
      </div>
      <pre className="max-h-80 overflow-auto p-4 font-mono text-xs leading-relaxed text-[#D8E6F5]">
        <code>{code}</code>
      </pre>
    </div>
  );
}

export function ApiAndTestingView() {
  return (
    <div className="space-y-8">
      <div className="rounded-xl border border-[#5CE1FF]/30 bg-[#0C1D2E]/80 p-4 text-sm text-[#D8EFFE]">
        <strong className="text-[#7DF9FF]">FriendlyWallet 1.1.0 includes built-in Sell Shop &amp; Daily Rewards:</strong> You no longer need external PrimeSeller to sell ores/drops—prices live in editable <span className="font-mono text-[#7DF9FF]">sell.yml</span> (defaults are balanced since your Turn 1 PrimeSeller list wasn&apos;t preserved). Below is the exact <span className="font-mono">FriendlyWalletAPI.java</span> (<span className="font-mono">tag()</span> / <span className="font-mono">clearTag()</span>) for your other plugins, plus the optional PrimeSeller bridge if you ever want it.
      </div>

      <CopyBlock title="Prompt snippet: tag() & clearTag()" code={PROMPT_EXAMPLE} />
      <CopyBlock title="FriendlyWalletAPI.java (exact plugin file)" code={API_FILE_CONTENT} />

      <CopyBlock
        title="PrimeSeller-Fork drop-in bridge (zero hard dependency)"
        code={PRIMESELLER_BRIDGE_CONTENT}
      />

      <section>
        <h2 className="mb-3 text-lg font-semibold text-white">
          Paper 1.21.11 + ExcellentEconomy 2.8.0 + Geyser Test Checklist
        </h2>
        <div className="divide-y divide-white/10 rounded-xl border border-white/10 bg-[#0C1521]">
          {TEST_STEPS.map((step) => (
            <div key={step.title} className="p-4">
              <div className="text-sm font-semibold text-[#7DF9FF]">{step.title}</div>
              <p className="mt-1 text-sm text-[#B0BEC5]">{step.detail}</p>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
