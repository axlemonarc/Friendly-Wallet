/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import { useState } from 'react';
import { Code2, Download, Layers, Terminal, Wallet } from 'lucide-react';
import { ChestSimulator } from './components/ChestSimulator';
import { BanknoteShowcase } from './components/BanknoteShowcase';
import { CodeBrowser } from './components/CodeBrowser';
import { ApiAndTestingView } from './components/ApiAndTestingView';
import { downloadFriendlyWalletZip, PROJECT_FILES } from './lib/projectFiles';

type TabId = 'menus' | 'notes' | 'files' | 'api';

const TABS: Array<{ id: TabId; label: string; icon: typeof Wallet }> = [
  { id: 'menus', label: 'Menu Preview', icon: Wallet },
  { id: 'notes', label: 'Banknotes', icon: Layers },
  { id: 'files', label: 'Files & GitHub', icon: Code2 },
  { id: 'api', label: 'API & PrimeSeller', icon: Terminal },
];

export default function App() {
  const [tab, setTab] = useState<TabId>('menus');
  const [smallCaps, setSmallCaps] = useState(true);
  const [downloading, setDownloading] = useState(false);

  const handleDownload = async () => {
    setDownloading(true);
    try {
      await downloadFriendlyWalletZip();
    } finally {
      setDownloading(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#090F18] text-[#EEF6FF]">
      <header className="border-b border-[#5CE1FF]/15 bg-[#0B131F]/95">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4 px-5 py-4">
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 items-center justify-center rounded-lg border border-[#5CE1FF]/40 bg-[#0E2235]">
              <Wallet className="h-5 w-5 text-[#7DF9FF]" />
            </div>
            <div>
              <h1 className="text-lg font-extrabold tracking-tight fw-gradient-text leading-none">
                FRIENDLY: NEW ERA
              </h1>
              <p className="mt-1 text-xs text-[#A5F3FF]">
                FriendlyWallet 1.1.0 · Paper 1.21.11 · ExcellentEconomy 2.8.0 · {PROJECT_FILES.length} files ready
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={() => setSmallCaps((v) => !v)}
              className="rounded-md border border-white/10 bg-[#101B2B] px-3 py-1.5 text-xs font-medium text-[#A5F3FF] transition hover:border-[#5CE1FF]/40 hover:text-white"
            >
              Mode: {smallCaps ? 'Java Small Caps' : 'Bedrock Plain'}
            </button>
            <button
              type="button"
              onClick={handleDownload}
              disabled={downloading}
              className="inline-flex items-center gap-1.5 rounded-md bg-[#5CE1FF] px-3.5 py-1.5 text-xs font-semibold text-[#06111D] transition hover:bg-[#7DF9FF] disabled:opacity-60"
            >
              <Download className="h-3.5 w-3.5" />
              {downloading ? 'Zipping…' : 'Download ZIP'}
            </button>
          </div>
        </div>

        <nav
          aria-label="Workspace sections"
          className="mx-auto flex max-w-7xl gap-1 overflow-x-auto px-5"
        >
          {TABS.map(({ id, label, icon: Icon }) => {
            const active = tab === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => setTab(id)}
                className={`inline-flex items-center gap-2 whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-medium transition ${
                  active
                    ? 'border-[#5CE1FF] text-white'
                    : 'border-transparent text-[#B0BEC5] hover:text-white'
                }`}
              >
                <Icon className={`h-4 w-4 ${active ? 'text-[#7DF9FF]' : 'text-[#B0BEC5]/70'}`} />
                {label}
              </button>
            );
          })}
        </nav>
      </header>

      <main className="mx-auto max-w-7xl px-5 py-7">
        {tab === 'menus' && <ChestSimulator smallCaps={smallCaps} />}
        {tab === 'notes' && <BanknoteShowcase smallCaps={smallCaps} />}
        {tab === 'files' && <CodeBrowser />}
        {tab === 'api' && <ApiAndTestingView />}
      </main>
    </div>
  );
}
