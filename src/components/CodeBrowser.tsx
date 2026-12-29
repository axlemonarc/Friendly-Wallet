import { useState } from 'react';
import { Check, Copy, Download, FileCode2, Folder } from 'lucide-react';
import { PROJECT_FILES, downloadFriendlyWalletZip, type ProjectFile } from '../lib/projectFiles';

const GROUPS: ProjectFile['group'][] = [
  'Build & GitHub',
  'Config & Resources',
  'Core & API',
  'Currencies & Notes',
  'Economy & Dialogs',
  'Menus & Listeners',
  'Storage & Utils',
  'PrimeSeller Kit',
];

export function CodeBrowser() {
  const [selectedPath, setSelectedPath] = useState(PROJECT_FILES[0].path);
  const [copied, setCopied] = useState(false);
  const [downloading, setDownloading] = useState(false);

  const activeFile = PROJECT_FILES.find((f) => f.path === selectedPath) ?? PROJECT_FILES[0];

  const handleCopy = async () => {
    await navigator.clipboard.writeText(activeFile.content);
    setCopied(true);
    setTimeout(() => setCopied(false), 1600);
  };

  const handleDownload = async () => {
    setDownloading(true);
    try {
      await downloadFriendlyWalletZip();
    } finally {
      setDownloading(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-col gap-4 rounded-xl border border-[#5CE1FF]/25 bg-[#0D1A2B] p-5 md:flex-row md:items-center md:justify-between">
        <div className="min-w-0">
          <h2 className="text-lg font-semibold text-white">Ready-to-Upload GitHub Repository</h2>
          <p className="mt-1 text-sm text-[#B0BEC5]">
            Includes <span className="font-mono text-[#7DF9FF]">.github/workflows/build.yml</span> with{' '}
            <span className="font-mono text-white">workflow_dispatch</span> — upload, click{' '}
            <strong className="text-white">Actions → Run workflow</strong>, and download{' '}
            <span className="font-mono text-[#55FF88]">FriendlyWallet-1.1.0.jar</span>.
          </p>
        </div>
        <button
          onClick={handleDownload}
          disabled={downloading}
          className="inline-flex shrink-0 items-center justify-center gap-2 rounded-lg bg-[#5CE1FF] px-4 py-2.5 text-sm font-semibold text-[#06111D] transition hover:bg-[#7DF9FF] disabled:opacity-60"
        >
          <Download className="h-4 w-4" />
          {downloading ? 'Preparing ZIP…' : `Download ZIP (${PROJECT_FILES.length} files)`}
        </button>
      </div>

      <div className="grid gap-4 lg:grid-cols-[300px_1fr]">
        <div className="max-h-[580px] overflow-y-auto rounded-xl border border-white/10 bg-[#0B1420] p-3">
          {GROUPS.map((group) => {
            const files = PROJECT_FILES.filter((f) => f.group === group);
            return (
              <div key={group} className="mb-4 last:mb-0">
                <div className="mb-1.5 flex items-center gap-1.5 px-2 text-[11px] font-semibold uppercase tracking-wider text-[#7DF9FF]">
                  <Folder className="h-3.5 w-3.5" />
                  {group}
                </div>
                <div className="space-y-0.5">
                  {files.map((file) => {
                    const name = file.path.split('/').pop() ?? file.path;
                    const active = file.path === selectedPath;
                    return (
                      <button
                        key={file.path}
                        onClick={() => setSelectedPath(file.path)}
                        className={`flex w-full items-center gap-2 rounded-md px-2.5 py-1.5 text-left text-xs transition ${
                          active
                            ? 'bg-[#5CE1FF]/20 text-white ring-1 ring-[#5CE1FF]/40'
                            : 'text-[#B0BEC5] hover:bg-white/5 hover:text-white'
                        }`}
                      >
                        <FileCode2 className="h-3.5 w-3.5 shrink-0 text-[#5CE1FF]/70" />
                        <span className="truncate font-mono">{name}</span>
                      </button>
                    );
                  })}
                </div>
              </div>
            );
          })}
        </div>

        <div className="flex max-h-[580px] flex-col overflow-hidden rounded-xl border border-white/10 bg-[#070C14]">
          <div className="flex items-center justify-between border-b border-white/10 bg-[#0D1624] px-4 py-2.5">
            <span className="truncate font-mono text-xs text-[#A5F3FF]">{activeFile.path}</span>
            <button
              onClick={handleCopy}
              className="inline-flex items-center gap-1.5 rounded-md border border-white/10 bg-white/5 px-2.5 py-1 text-xs text-white transition hover:bg-white/10"
            >
              {copied ? <Check className="h-3.5 w-3.5 text-[#55FF88]" /> : <Copy className="h-3.5 w-3.5" />}
              {copied ? 'Copied' : 'Copy file'}
            </button>
          </div>
          <pre className="flex-1 overflow-auto p-4 font-mono text-xs leading-relaxed text-[#D8E6F5]">
            <code>{activeFile.content}</code>
          </pre>
        </div>
      </div>
    </div>
  );
}
