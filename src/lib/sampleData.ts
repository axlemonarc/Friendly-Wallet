export interface BanknoteTier {
  value: number;
  label: string;
  displayName?: string;
  flavor: string;
  colorName: string;
  titleColor: string;
  titleGradientEnd: string;
  nameColor: string;
  accentColor: string;
  borderColor: string;
  divider: string;
  cardBg: string;
  textColor: string;
  modelDataOffset: number;
}

export const AUREL_TIERS: BanknoteTier[] = [
  {
    value: 1,
    label: 'Emerald Series',
    flavor: 'Everyday Mint · Legal Tender',
    colorName: 'Green',
    titleColor: '#6EE7B7',
    titleGradientEnd: '#16A34A',
    nameColor: '#38D39F',
    accentColor: '#16A34A',
    borderColor: '#22C55E',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #0E291F 0%, #143A2A 100%)',
    textColor: '#D1FAE5',
    modelDataOffset: 1,
  },
  {
    value: 5,
    label: 'Sapphire Series',
    flavor: 'Deep Sapphire Reserve',
    colorName: 'Blue',
    titleColor: '#60A5FA',
    titleGradientEnd: '#1E90FF',
    nameColor: '#60A5FA',
    accentColor: '#1E90FF',
    borderColor: '#3B82F6',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #0D1F3B 0%, #123163 100%)',
    textColor: '#DBEAFE',
    modelDataOffset: 5,
  },
  {
    value: 10,
    label: 'Parchment Series',
    flavor: 'Off-White Classic Bill',
    colorName: 'Beige / Off-White',
    titleColor: '#FFFDF5',
    titleGradientEnd: '#D6CBB3',
    nameColor: '#F5EFE0',
    accentColor: '#C4B79D',
    borderColor: '#E7DEC8',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #2D2A23 0%, #464034 100%)',
    textColor: '#F5EFE0',
    modelDataOffset: 10,
  },
  {
    value: 20,
    label: 'Rose Series',
    flavor: 'Velvet Rose Treasury',
    colorName: 'Pink',
    titleColor: '#F9A8D4',
    titleGradientEnd: '#EC4899',
    nameColor: '#F472B6',
    accentColor: '#EC4899',
    borderColor: '#F472B6',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #2D1322 0%, #471B34 100%)',
    textColor: '#FCE7F3',
    modelDataOffset: 20,
  },
  {
    value: 50,
    label: 'Crimson Series',
    flavor: 'Crimson Seal Edition',
    colorName: 'Red',
    titleColor: '#FCA5A5',
    titleGradientEnd: '#DC2626',
    nameColor: '#F87171',
    accentColor: '#DC2626',
    borderColor: '#EF4444',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #2D1214 0%, #4A191D 100%)',
    textColor: '#FEE2E2',
    modelDataOffset: 50,
  },
  {
    value: 100,
    label: 'Cyan Series',
    flavor: 'New Era Cyan Standard',
    colorName: 'Cyan',
    titleColor: '#7DF9FF',
    titleGradientEnd: '#06B6D4',
    nameColor: '#5CE1FF',
    accentColor: '#06B6D4',
    borderColor: '#7DF9FF',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #0B2A36 0%, #0E3F50 100%)',
    textColor: '#CFFAFE',
    modelDataOffset: 100,
  },
  {
    value: 500,
    label: 'Ivory Obsidian',
    flavor: 'White & Black Vault Issue',
    colorName: 'White w/ Black',
    titleColor: '#FFFFFF',
    titleGradientEnd: '#94A3B8',
    nameColor: '#FFFFFF',
    accentColor: '#334155',
    borderColor: '#E2E8F0',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #F1F5F9 0%, #E2E8F0 55%, #1E242B 100%)',
    textColor: '#0F172A',
    modelDataOffset: 500,
  },
  {
    value: 1000,
    label: 'Obsidian Matte',
    flavor: 'Matte Black · Apex Reserve',
    colorName: 'Black Matte',
    titleColor: '#CBD5E1',
    titleGradientEnd: '#64748B',
    nameColor: '#94A3B8',
    accentColor: '#1E293B',
    borderColor: '#7DF9FF',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #12151B 0%, #1F242E 100%)',
    textColor: '#E5E7EB',
    modelDataOffset: 1000,
  },
];

export const XP_TIERS: BanknoteTier[] = [
  {
    value: 1,
    label: 'Spark Series',
    flavor: 'Tiny Stored Charge',
    colorName: 'Light Green',
    titleColor: '#BBF7D0',
    titleGradientEnd: '#22C55E',
    nameColor: '#86EFAC',
    accentColor: '#16A34A',
    borderColor: '#4ADE80',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #0E291A 0%, #163C27 100%)',
    textColor: '#DCFCE7',
    modelDataOffset: 1,
  },
  {
    value: 10,
    label: 'Charge Series',
    flavor: 'Bottled Enchanting Energy',
    colorName: 'Emerald',
    titleColor: '#86EFAC',
    titleGradientEnd: '#10B981',
    nameColor: '#4ADE80',
    accentColor: '#059669',
    borderColor: '#34D399',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #0A291F 0%, #0E3F30 100%)',
    textColor: '#D1FAE5',
    modelDataOffset: 10,
  },
  {
    value: 30,
    label: 'Surge Series',
    flavor: 'High-Output Teal Cell',
    colorName: 'Teal',
    titleColor: '#99F6E4',
    titleGradientEnd: '#0D9488',
    nameColor: '#2DD4BF',
    accentColor: '#0F766E',
    borderColor: '#5EEAD4',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #0B2A29 0%, #0F3E3D 100%)',
    textColor: '#CCFBF1',
    modelDataOffset: 30,
  },
  {
    value: 100,
    label: 'Apex Series',
    flavor: 'Condensed Aqua Core',
    colorName: 'Aqua Cyan',
    titleColor: '#A5F3FF',
    titleGradientEnd: '#06B6D4',
    nameColor: '#5CE1FF',
    accentColor: '#0284C7',
    borderColor: '#7DF9FF',
    divider: '━━━━━━━━━━━━━━━━━━━━',
    cardBg: 'linear-gradient(135deg, #0A2635 0%, #0F3A52 100%)',
    textColor: '#CFFAFE',
    modelDataOffset: 100,
  },
];

export interface SamplePlayer {
  uuid: string;
  name: string;
  online: boolean;
  aurels: number;
  xp: number;
  firstJoined: string;
  lastSeen: string;
  streak: number;
  referrals: number;
  totalEarned: number;
  totalSpent: number;
  biggestSale: number;
  oresSold: number;
  mobKills: number;
  playerKills: number;
  distanceKm: number;
}

export const SAMPLE_PLAYERS: SamplePlayer[] = [
  {
    uuid: 'a01',
    name: 'axlemonarc',
    online: true,
    aurels: 14820,
    xp: 2450,
    firstJoined: '12.09.2026',
    lastSeen: '28.12.2026',
    streak: 14,
    referrals: 5,
    totalEarned: 39400,
    totalSpent: 24580,
    biggestSale: 2560,
    oresSold: 1842,
    mobKills: 912,
    playerKills: 7,
    distanceKm: 184.6,
  },
  {
    uuid: 'a02',
    name: 'KairoVex',
    online: true,
    aurels: 11250,
    xp: 1190,
    firstJoined: '19.09.2026',
    lastSeen: '28.12.2026',
    streak: 6,
    referrals: 2,
    totalEarned: 22100,
    totalSpent: 10850,
    biggestSale: 1420,
    oresSold: 960,
    mobKills: 640,
    playerKills: 3,
    distanceKm: 121.4,
  },
  {
    uuid: 'a03',
    name: 'MiraSolis',
    online: false,
    aurels: 8740,
    xp: 640,
    firstJoined: '02.10.2026',
    lastSeen: '27.12.2026',
    streak: 3,
    referrals: 4,
    totalEarned: 15900,
    totalSpent: 7160,
    biggestSale: 880,
    oresSold: 715,
    mobKills: 412,
    playerKills: 1,
    distanceKm: 93.2,
  },
  {
    uuid: 'a04',
    name: 'TaroBuildz',
    online: false,
    aurels: 4310,
    xp: 310,
    firstJoined: '15.10.2026',
    lastSeen: '26.12.2026',
    streak: 1,
    referrals: 0,
    totalEarned: 7820,
    totalSpent: 3510,
    biggestSale: 420,
    oresSold: 380,
    mobKills: 195,
    playerKills: 0,
    distanceKm: 48.9,
  },
];

export interface SampleTx {
  id: number;
  time: string;
  date: string;
  player: string;
  currency: 'coins' | 'xp';
  amount: number;
  tax: number;
  before: number;
  after: number;
  source: string;
  reason: string;
  noteId: string;
}

export const SAMPLE_TXS: SampleTx[] = [
  {
    id: 104,
    time: '28.12.2026 14:04',
    date: '28.12.2026',
    player: 'axlemonarc',
    currency: 'coins',
    amount: 85,
    tax: 15,
    before: 14735,
    after: 14820,
    source: 'FriendlyWallet',
    reason: 'Redeemed $100 (-$15 tax)',
    noteId: 'FW-4C8A-19D2',
  },
  {
    id: 103,
    time: '28.12.2026 13:52',
    date: '28.12.2026',
    player: 'axlemonarc',
    currency: 'coins',
    amount: 640,
    tax: 0,
    before: 14095,
    after: 14735,
    source: 'PrimeSeller',
    reason: 'Sold 16x DIAMOND',
    noteId: '',
  },
  {
    id: 102,
    time: '28.12.2026 12:18',
    date: '28.12.2026',
    player: 'KairoVex',
    currency: 'coins',
    amount: -500,
    tax: 0,
    before: 11750,
    after: 11250,
    source: 'FriendlyWallet',
    reason: 'Withdrew 1 note ($500)',
    noteId: 'FW-92FE-0A31',
  },
  {
    id: 101,
    time: '27.12.2026 21:10',
    date: '27.12.2026',
    player: 'axlemonarc',
    currency: 'xp',
    amount: -100,
    tax: 0,
    before: 2550,
    after: 2450,
    source: 'FriendlyWallet',
    reason: 'Withdrew 1 note (100 XP)',
    noteId: 'FW-7B11-88CE',
  },
  {
    id: 100,
    time: '27.12.2026 18:45',
    date: '27.12.2026',
    player: 'MiraSolis',
    currency: 'coins',
    amount: 250,
    tax: 0,
    before: 8490,
    after: 8740,
    source: 'Unknown',
    reason: 'Unknown',
    noteId: '',
  },
];

export const TEST_STEPS = [
  {
    title: '1. Startup & ExcellentEconomy 2.8.0 Hook',
    detail:
      'Place FriendlyWallet.jar beside Paper 1.21.11, ExcellentEconomy 2.8.0, Vault, and optional Floodgate. Confirm console logs "Hooked ExcellentEconomy balance event" and generates a fresh secret in plugins/FriendlyWallet/config.yml.',
  },
  {
    title: '2. Unique Banknote Tiers & 15% Tax',
    detail:
      'Run /fw → Withdraw → Aurel. Withdraw 1, 5, 10, 20, 50, 100, 500, and 1000 and verify each note colour matches your tier list, shows a unique FW-XXXX-XXXX ID, refuses stacking, and cannot be placed on the ground.',
  },
  {
    title: '3. Single-Use Redemption & Atomic Anti-Dupe',
    detail:
      'Right-click a $100 Aurel note. Confirm balance increases by +$85 (-$15 tax), History logs "Redeemed $100 (-$15 tax)" with its note ID, and reusing a cloned copy of the same note ID is rejected.',
  },
  {
    title: '4. Paper Dialog Auto-Split & XP Notes',
    detail:
      'Click Custom Amount in Withdraw (Aurel), type 1.25k in the Paper Dialog, verify it splits into 1000 + 100×2 + 50 unique notes. Repeat with XP (e.g. 70 → 30×2 + 10).',
  },
  {
    title: '5. Double-Log Check & Untagged Events',
    detail:
      'Run an ExcellentEconomy admin give command and a Vault-based purchase on both an online and offline player. Verify History/Staff Ledger records exactly ONE row per change (never duplicated) and untagged changes show "Unknown".',
  },
  {
    title: '6. Directory, Profiles, Streaks & Referrals',
    detail:
      'Check Directory lists joined players richest-first. Click another player to confirm balances show first, extra stats (first joined, last seen, streak, referrals, kills, distance, earned, spent, biggest sale, ores sold) open on click, and their history button is hidden for non-ops.',
  },
  {
    title: '7. Bedrock (Geyser + Floodgate) Check',
    detail:
      'Join from Bedrock, open /fw, confirm plain readable labels (no broken small-caps glyphs) and Paper Dialog inputs translate cleanly to Bedrock forms (or flip display.chat-fallback-for-bedrock: true if needed).',
  },
];
