import { useState } from 'react';
import { Check, Copy } from 'lucide-react';
import { API_FILE_CONTENT, PRIMESELLER_BRIDGE_CONTENT } from '../lib/projectFiles';
import { TEST_STEPS } from '../lib/sampleData';

const PROMPT_EXAMPLE = `// Paste this into your update prompts for FriendlyCore, LandClaims, Friends, or Contracts:
// Add softdepend: [FriendlyWallet] to plugin.yml and guard calls if FriendlyWallet isn't loaded.
import com.friendlywallet.api.FriendlyWalletAPI;

// 1) FriendlyCore (shop / utility rewards / fees)
FriendlyWalletAPI.tag(player.getUniqueId(), "FriendlyCore", "Core reward: " + rewardName);
try {
    economy.depositPlayer(player, amount);
} finally {
    FriendlyWalletAPI.clearTag(player.getUniqueId());
}

// 2) LandClaims (buying / refunding claim blocks)
FriendlyWalletAPI.tag(player.getUniqueId(), "LandClaims", "Bought " + blocks + " claim blocks");
try {
    economy.withdrawPlayer(player, cost);
} finally {
    FriendlyWalletAPI.clearTag(player.getUniqueId());
}

// 3) Friends (referral rewards)
FriendlyWalletAPI.tag(player.getUniqueId(), "Friends", "Referral bonus: " + invitedName);
try {
    economy.depositPlayer(player, bonus);
} finally {
    FriendlyWalletAPI.clearTag(player.getUniqueId());
}

// 4) Contracts (contract & mission payouts)
FriendlyWalletAPI.tag(player.getUniqueId(), "Contracts", "Completed " + type + ": " + title);
try {
    economy.depositPlayer(player, payout);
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
      <pre className="max-h-96 overflow-auto p-4 font-mono text-xs leading-relaxed text-[#D8E6F5]">
        <code>{code}</code>
      </pre>
    </div>
  );
}

export function ApiAndTestingView() {
  return (
    <div className="space-y-8">
      <div className="rounded-xl border border-[#5CE1FF]/30 bg-[#0C1D2E]/80 p-4 text-sm text-[#D8EFFE]">
        <strong className="text-[#7DF9FF]">FriendlyWallet 1.1.1 API &amp; Plugin Prompts:</strong> Your built-in ore shop uses your exact 10 ores from <span className="font-mono text-[#7DF9FF]">sell.yml</span> (no mob drops). Below are copy-paste <span className="font-mono">tag()</span> / <span className="font-mono">clearTag()</span> snippets ready for <strong>FriendlyCore</strong>, <strong>LandClaims</strong>, <strong>Friends</strong>, and <strong>Contracts</strong>, plus the exact <span className="font-mono">FriendlyWalletAPI.java</span> file.
      </div>

      <CopyBlock
        title="Ready-to-paste snippets: FriendlyCore · LandClaims · Friends · Contracts"
        code={PROMPT_EXAMPLE}
      />
      <CopyBlock title="FriendlyWalletAPI.java (exact plugin file)" code={API_FILE_CONTENT} />

      <CopyBlock
        title="Optional PrimeSeller-Fork drop-in bridge (zero hard dependency)"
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
