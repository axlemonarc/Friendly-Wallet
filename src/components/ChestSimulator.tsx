import { useMemo, useState } from 'react';
import {
  ArrowLeft,
  BookOpen,
  CalendarCheck,
  Clock,
  Coins,
  Compass,
  FileText,
  Filter,
  Flame,
  Footprints,
  Gem,
  Gift,
  MapPin,
  Pickaxe,
  Repeat,
  Search,
  Shield,
  Sparkles,
  Store,
  Sword,
  Users,
  X,
} from 'lucide-react';
import {
  autoSplitDenominations,
  calculateDepositTax,
  calculateSellPayout,
  formatNumber,
  getDailyReward,
  parseShorthandAmount,
  toSmallCaps,
  totalNotesCount,
} from '../lib/economy';
import {
  AUREL_TIERS,
  DAILY_REWARDS,
  SAMPLE_PLAYERS,
  SAMPLE_TXS,
  SELL_ITEMS,
  XP_TIERS,
  type SamplePlayer,
  type SellShopItem,
} from '../lib/sampleData';

type Screen =
  | 'HOME'
  | 'WITHDRAW_SELECT'
  | 'WITHDRAW_DETAIL'
  | 'SELL'
  | 'DAILY'
  | 'HISTORY'
  | 'DIRECTORY'
  | 'PROFILE_BALANCES'
  | 'PROFILE_STATS'
  | 'STAFF';

interface DialogState {
  title: string;
  description: string;
  label: string;
  initial: string;
  placeholder: string;
  onSubmit: (val: string) => void;
}

interface SlotDef {
  slot: number;
  label: string;
  sublabel?: string;
  accent?: string;
  bg?: string;
  border?: string;
  icon?: React.ReactNode;
  lore?: Array<{ text: string; color?: string; bold?: boolean; plain?: boolean }>;
  onClick?: () => void;
  ariaLabel: string;
}

export function ChestSimulator({ smallCaps }: { smallCaps: boolean }) {
  const [screen, setScreen] = useState<Screen>('HOME');
  const [currency, setCurrency] = useState<'coins' | 'xp'>('coins');
  const [sellCategory, setSellCategory] = useState<'ores' | 'drops'>('ores');
  const [sellInventory, setSellInventory] = useState<SellShopItem[]>(SELL_ITEMS);
  const [selectedUuid, setSelectedUuid] = useState<string>('a01');
  const [historyFilter, setHistoryFilter] = useState<'all' | 'coins' | 'xp'>('all');
  const [historyDate, setHistoryDate] = useState('');
  const [dirSearch, setDirSearch] = useState('');
  const [staffSearch, setStaffSearch] = useState('');
  const [isOp, setIsOp] = useState(true);
  const [hovered, setHovered] = useState<SlotDef | null>(null);
  const [toast, setToast] = useState<string | null>(null);
  const [dialog, setDialog] = useState<DialogState | null>(null);
  const [dialogInput, setDialogInput] = useState('');
  const [balanceAurel, setBalanceAurel] = useState(14820);
  const [balanceXp, setBalanceXp] = useState(2450);
  const [streak] = useState(14);
  const [claimedToday, setClaimedToday] = useState(false);
  const [oresSold, setOresSold] = useState(1842);
  const [biggestSale, setBiggestSale] = useState(2560);

  const fmt = (text: string) => toSmallCaps(text, smallCaps);
  const activePlayer: SamplePlayer =
    SAMPLE_PLAYERS.find((p) => p.uuid === selectedUuid) ?? SAMPLE_PLAYERS[0];

  const notify = (msg: string) => setToast(msg);

  const openDialog = (cfg: DialogState) => {
    setDialogInput(cfg.initial);
    setDialog(cfg);
  };

  const submitWithdraw = (cur: 'coins' | 'xp', rawVal: number, split: boolean) => {
    const denoms = cur === 'coins' ? AUREL_TIERS.map((t) => t.value) : XP_TIERS.map((t) => t.value);
    const bal = cur === 'coins' ? balanceAurel : balanceXp;
    if (rawVal > bal) {
      notify(`Insufficient ${cur === 'coins' ? 'Aurel' : 'XP'} balance.`);
      return;
    }
    const breakdown = split ? autoSplitDenominations(rawVal, denoms) : [{ value: rawVal, count: 1 }];
    const count = totalNotesCount(breakdown);
    if (count > 512) {
      notify(`Blocked: ${count} notes exceeds max-notes-per-withdraw (512).`);
      return;
    }
    if (cur === 'coins') setBalanceAurel((b) => b - rawVal);
    else setBalanceXp((b) => b - rawVal);
    const summary = breakdown.map((b) => `${b.count}×${cur === 'coins' ? '$' : ''}${b.value}`).join(', ');
    notify(
      `Withdrew ${cur === 'coins' ? '$' + formatNumber(rawVal) : rawVal + ' XP'} → ${count} stackable ${
        count === 1 ? 'note' : 'notes'
      }: ${summary}`,
    );
  };

  const executeSale = (onlyId?: string, handOnly = false) => {
    const targets = sellInventory.filter((item) => {
      if (item.owned <= 0) return false;
      if (onlyId) return item.id === onlyId;
      if (handOnly) return item.category === sellCategory;
      return true;
    });
    const chosen = handOnly ? targets.slice(0, 1) : targets;
    if (chosen.length === 0) {
      notify(onlyId ? 'None of that item left in your inventory.' : 'No sellable ores or drops left in inventory.');
      return;
    }
    const summary = calculateSellPayout(
      chosen.map((c) => ({ qty: c.owned, unitPrice: c.unitPrice, countsAsOre: c.countsAsOre })),
    );
    const soldIds = new Set(chosen.map((c) => c.id));
    setSellInventory((prev) => prev.map((it) => (soldIds.has(it.id) ? { ...it, owned: 0 } : it)));
    setBalanceAurel((b) => Math.round((b + summary.totalPayout) * 100) / 100);
    if (summary.oresSold > 0) setOresSold((o) => o + summary.oresSold);
    if (summary.totalPayout > biggestSale) setBiggestSale(summary.totalPayout);
    const label =
      chosen.length === 1
        ? `Sold ${chosen[0].owned}× ${chosen[0].id}`
        : `Sold ${summary.totalItems} items (${chosen.length} types)`;
    notify(`${label} → +$${formatNumber(summary.totalPayout)}`);
  };

  const claimDaily = () => {
    if (claimedToday) {
      notify('You already claimed today’s reward! Next reset at midnight EST.');
      return;
    }
    const reward = getDailyReward(streak, 250);
    const totalAurels = reward.aurels + reward.milestoneBonus;
    setClaimedToday(true);
    setBalanceAurel((b) => b + totalAurels);
    setBalanceXp((x) => x + reward.xp);
    notify(
      `Claimed Day ${reward.day} reward: +$${formatNumber(totalAurels)} & +${reward.xp} XP${
        reward.isMilestone ? ' (Includes 30-day milestone bonus!)' : ''
      }!`,
    );
  };

  const goBack = () => {
    if (screen === 'WITHDRAW_DETAIL') setScreen('WITHDRAW_SELECT');
    else if (screen === 'PROFILE_STATS') setScreen('PROFILE_BALANCES');
    else if (screen === 'PROFILE_BALANCES') setScreen('DIRECTORY');
    else setScreen('HOME');
  };

  const filteredHistory = useMemo(() => {
    return SAMPLE_TXS.filter((tx) => {
      if (tx.player !== 'axlemonarc') return false;
      if (historyFilter !== 'all' && tx.currency !== historyFilter) return false;
      if (historyDate && tx.date !== historyDate) return false;
      return true;
    });
  }, [historyFilter, historyDate]);

  const filteredDir = useMemo(() => {
    const q = dirSearch.trim().toLowerCase();
    return [...SAMPLE_PLAYERS]
      .sort((a, b) => b.aurels - a.aurels)
      .filter((p) => !q || p.name.toLowerCase().includes(q));
  }, [dirSearch]);

  const filteredStaff = useMemo(() => {
    const q = staffSearch.trim().toLowerCase();
    return SAMPLE_TXS.filter((tx) => {
      if (historyDate && tx.date !== historyDate) return false;
      if (!q) return true;
      return (
        tx.player.toLowerCase().includes(q) ||
        tx.source.toLowerCase().includes(q) ||
        tx.reason.toLowerCase().includes(q) ||
        tx.noteId.toLowerCase().includes(q)
      );
    });
  }, [staffSearch, historyDate]);

  const slotMap = new Map<number, SlotDef>();

  // Fixed navigation buttons across every screen
  if (screen !== 'HOME') {
    slotMap.set(45, {
      slot: 45,
      label: '← back',
      accent: '#7DF9FF',
      bg: '#132638',
      border: '#5CE1FF',
      icon: <ArrowLeft className="h-4 w-4 text-[#7DF9FF]" />,
      lore: [{ text: 'Return to previous menu', color: '#B0BEC5' }],
      onClick: goBack,
      ariaLabel: 'Back',
    });
  }
  slotMap.set(49, {
    slot: 49,
    label: '✖ close',
    accent: '#FF6B6B',
    bg: '#2A1417',
    border: '#FF6B6B',
    icon: <X className="h-4 w-4 text-[#FF6B6B]" />,
    lore: [{ text: 'Close menu (returns to Home in preview)', color: '#B0BEC5' }],
    onClick: () => setScreen('HOME'),
    ariaLabel: 'Close menu',
  });

  if (screen === 'HOME') {
    slotMap.set(4, {
      slot: 4,
      label: 'axlemonarc',
      accent: '#A5F3FF',
      bg: '#122536',
      border: '#7DF9FF',
      icon: <span className="text-xs font-bold text-[#A5F3FF]">AX</span>,
      lore: [
        { text: 'axlemonarc', color: '#A5F3FF', plain: true, bold: true },
        { text: 'Balances', color: '#FFFFFF', bold: true },
        { text: `» $${formatNumber(balanceAurel)}`, color: '#5CE1FF', plain: true },
        { text: `» ${formatNumber(balanceXp)} XP`, color: '#55FF99', plain: true },
      ],
      onClick: () => {
        setSelectedUuid('a01');
        setScreen('PROFILE_BALANCES');
      },
      ariaLabel: 'My player head and balances',
    });
    // Row 2: primary actions (20, 22, 24)
    slotMap.set(20, {
      slot: 20,
      label: 'withdraw',
      accent: '#5CE1FF',
      bg: '#0E2436',
      border: '#5CE1FF',
      icon: <Coins className="h-4 w-4 text-[#5CE1FF]" />,
      lore: [
        { text: 'Turn balances into stackable notes', color: '#B0BEC5', plain: true },
        { text: 'Aurel (15% dep. tax) & Experience', color: '#7DF9FF', plain: true },
      ],
      onClick: () => setScreen('WITHDRAW_SELECT'),
      ariaLabel: 'Open Withdraw menu',
    });
    slotMap.set(22, {
      slot: 22,
      label: 'sell shop',
      accent: '#55FF88',
      bg: '#0E2B1E',
      border: '#55FF88',
      icon: <Store className="h-4 w-4 text-[#55FF88]" />,
      lore: [
        { text: 'Sell ores & drops right here', color: '#B0BEC5', plain: true },
        { text: 'Updates sales stats & ledger', color: '#A5F3FF', plain: true },
      ],
      onClick: () => setScreen('SELL'),
      ariaLabel: 'Open Sell Shop',
    });
    slotMap.set(24, {
      slot: 24,
      label: 'daily',
      accent: '#FFD166',
      bg: '#2A2310',
      border: '#FFD166',
      icon: <Gift className="h-4 w-4 text-[#FFD166]" />,
      lore: [
        { text: '7-day streak reward track', color: '#B0BEC5', plain: true },
        { text: 'Direct Aurel & XP payouts', color: '#55FF88', plain: true },
      ],
      onClick: () => setScreen('DAILY'),
      ariaLabel: 'Open Daily Rewards',
    });
    // Row 3: ledger & community (29, 31, 33) — 3x2 centered grid with zero gap for everyone!
    slotMap.set(29, {
      slot: 29,
      label: 'history',
      accent: '#7DF9FF',
      bg: '#0F2536',
      border: '#7DF9FF',
      icon: <BookOpen className="h-4 w-4 text-[#7DF9FF]" />,
      lore: [
        { text: 'Your personal ledger', color: '#B0BEC5', plain: true },
        { text: 'Filter by date & currency', color: '#A5F3FF', plain: true },
      ],
      onClick: () => setScreen('HISTORY'),
      ariaLabel: 'Open History menu',
    });
    slotMap.set(31, {
      slot: 31,
      label: 'my profile',
      accent: '#FFFFFF',
      bg: '#142230',
      border: '#94A3B8',
      icon: <Compass className="h-4 w-4 text-white" />,
      lore: [
        { text: 'Balances, streak & referrals', color: '#B0BEC5', plain: true },
        { text: 'Click stats for full breakdown', color: '#A5F3FF', plain: true },
      ],
      onClick: () => {
        setSelectedUuid('a01');
        setScreen('PROFILE_BALANCES');
      },
      ariaLabel: 'Open My Profile',
    });
    slotMap.set(33, {
      slot: 33,
      label: 'directory',
      accent: '#A5F3FF',
      bg: '#102436',
      border: '#A5F3FF',
      icon: <Users className="h-4 w-4 text-[#A5F3FF]" />,
      lore: [
        { text: 'Browse every joined player', color: '#B0BEC5', plain: true },
        { text: 'Sorted richest first', color: '#5CE1FF', plain: true },
      ],
      onClick: () => setScreen('DIRECTORY'),
      ariaLabel: 'Open Directory menu',
    });
    // Staff Records tucked cleanly into bottom-right slot 53 (no hole in the 3x2 grid)
    if (isOp) {
      slotMap.set(53, {
        slot: 53,
        label: 'staff',
        accent: '#FFD166',
        bg: '#2A2310',
        border: '#FFD166',
        icon: <Shield className="h-4 w-4 text-[#FFD166]" />,
        lore: [
          { text: 'Op-only audit records', color: '#FFD166' },
          { text: 'Search by player, source or reason', color: '#B0BEC5', plain: true },
        ],
        onClick: () => setScreen('STAFF'),
        ariaLabel: 'Open Staff Records',
      });
    }
  } else if (screen === 'WITHDRAW_SELECT') {
    slotMap.set(4, {
      slot: 4,
      label: 'currency',
      accent: '#FFFFFF',
      bg: '#122234',
      border: '#5CE1FF',
      icon: <Sparkles className="h-4 w-4 text-white" />,
      lore: [{ text: 'Select which currency to withdraw', color: '#B0BEC5' }],
      ariaLabel: 'Choose currency',
    });
    slotMap.set(21, {
      slot: 21,
      label: 'aurels',
      accent: '#5CE1FF',
      bg: '#0E2438',
      border: '#5CE1FF',
      icon: <Coins className="h-4 w-4 text-[#5CE1FF]" />,
      lore: [
        { text: `Balance: $${formatNumber(balanceAurel)}`, color: '#5CE1FF', plain: true },
        { text: 'Deposit tax: 15%', color: '#FF6B6B', plain: true },
        { text: 'Click to view 8 coloured tiers', color: '#7DF9FF' },
      ],
      onClick: () => {
        setCurrency('coins');
        setScreen('WITHDRAW_DETAIL');
      },
      ariaLabel: 'Withdraw Aurels',
    });
    slotMap.set(23, {
      slot: 23,
      label: 'xp',
      accent: '#55FF99',
      bg: '#0D291C',
      border: '#55FF99',
      icon: <Gem className="h-4 w-4 text-[#55FF99]" />,
      lore: [
        { text: `Balance: ${formatNumber(balanceXp)} XP`, color: '#55FF99', plain: true },
        { text: 'Deposit tax: 0%', color: '#55FF88', plain: true },
        { text: 'Click to view 4 XP tiers', color: '#7DF9FF' },
      ],
      onClick: () => {
        setCurrency('xp');
        setScreen('WITHDRAW_DETAIL');
      },
      ariaLabel: 'Withdraw Experience',
    });
  } else if (screen === 'WITHDRAW_DETAIL') {
    const tiers = currency === 'coins' ? AUREL_TIERS : XP_TIERS;
    const denomSlots = currency === 'coins' ? [19, 21, 23, 25, 28, 30, 32, 34] : [19, 21, 23, 25];
    slotMap.set(4, {
      slot: 4,
      label: currency === 'coins' ? `$${formatNumber(balanceAurel)}` : `${formatNumber(balanceXp)} XP`,
      accent: currency === 'coins' ? '#5CE1FF' : '#55FF99',
      bg: '#102132',
      border: currency === 'coins' ? '#5CE1FF' : '#55FF99',
      icon: <Coins className="h-4 w-4" style={{ color: currency === 'coins' ? '#5CE1FF' : '#55FF99' }} />,
      lore: [
        { text: currency === 'coins' ? 'Aurel Wallet (15% deposit tax)' : 'Experience Wallet (0% tax)', color: '#FFFFFF', plain: true },
        { text: 'Stackable notes (up to 64)', color: '#A5F3FF', plain: true },
      ],
      ariaLabel: 'Wallet balance summary',
    });
    tiers.forEach((tier, idx) => {
      const slot = denomSlots[idx];
      const tax = currency === 'coins' ? calculateDepositTax(tier.value, 15) : null;
      const formattedVal = currency === 'coins' ? `$${tier.value}` : `${tier.value} XP`;
      const billName = currency === 'coins' ? 'Aurel Note' : 'Experience Note';
      slotMap.set(slot, {
        slot,
        label: formattedVal,
        accent: tier.textColor,
        bg: tier.cardBg,
        border: tier.borderColor,
        icon: <FileText className="h-3.5 w-3.5" style={{ color: tier.textColor }} />,
        lore: [
          { text: `${formattedVal} ${fmt(billName)}`, color: tier.nameColor, bold: true, plain: true },
          { text: tier.label, color: tier.titleColor, bold: true },
          { text: tier.flavor, color: '#B0BEC5', plain: true },
          ...(tax && tax.taxAmount > 0
            ? [{ text: `Redeems: $${tax.net} (-$${tax.taxAmount} tax)`, color: '#FF6B6B', plain: true }]
            : [{ text: 'Redeems: Full value (0% tax)', color: '#55FF88', plain: true }]),
          { text: 'Click to withdraw', color: tier.borderColor, bold: true },
        ],
        onClick: () => submitWithdraw(currency, tier.value, false),
        ariaLabel: `Withdraw ${tier.value} ${currency}`,
      });
    });
    slotMap.set(39, {
      slot: 39,
      label: 'custom',
      accent: '#7DF9FF',
      bg: '#10283D',
      border: '#7DF9FF',
      icon: <Search className="h-4 w-4 text-[#7DF9FF]" />,
      lore: [
        { text: 'Opens Paper 1.21.11 Dialog', color: '#7DF9FF', plain: true },
        { text: 'Supports shorthand like 1.25k', color: '#B0BEC5', plain: true },
        { text: 'Auto-splits into stackable notes', color: '#A5F3FF', plain: true },
      ],
      onClick: () =>
        openDialog({
          title: `Withdraw ${currency === 'coins' ? 'Aurels' : 'Experience'}`,
          description: 'Enter a whole amount (supports shorthand like 1k or 2.5k). Auto-splits into stackable notes.',
          label: 'Amount',
          initial: currency === 'coins' ? '1250' : '70',
          placeholder: 'e.g. 1250 or 1.25k',
          onSubmit: (val) => {
            const parsed = parseShorthandAmount(val);
            if (!parsed) {
              notify('Invalid amount. Enter a whole positive number like 1250 or 1.25k.');
              return;
            }
            submitWithdraw(currency, parsed, true);
          },
        }),
      ariaLabel: 'Custom withdraw amount dialog',
    });
    slotMap.set(41, {
      slot: 41,
      label: 'redeem all',
      accent: '#55FF88',
      bg: '#0E2B1E',
      border: '#55FF88',
      icon: <Sparkles className="h-4 w-4 text-[#55FF88]" />,
      lore: [
        { text: 'Simulates Shift+Right-Click stack redeem', color: '#B0BEC5', plain: true },
        { text: '5× $100 (-$75 tax) → +$425 Aurels', color: '#55FF88', plain: true },
      ],
      onClick: () => {
        const tax = calculateDepositTax(500, 15);
        setBalanceAurel((b) => b + tax.net);
        notify(`Redeemed 5× $100 (-$${tax.taxAmount} tax) → +$${tax.net} in 1 ledger row.`);
      },
      ariaLabel: 'Redeem sample banknote stack',
    });
  } else if (screen === 'SELL') {
    const visibleItems = sellInventory.filter((i) => i.category === sellCategory);
    const sellSlots = [10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34];

    slotMap.set(3, {
      slot: 3,
      label: `$${formatNumber(balanceAurel)}`,
      accent: '#5CE1FF',
      bg: '#0E2438',
      border: '#5CE1FF',
      icon: <Coins className="h-4 w-4 text-[#5CE1FF]" />,
      lore: [
        { text: 'Wallet Balance', color: '#5CE1FF', bold: true },
        { text: `$${formatNumber(balanceAurel)}`, color: '#FFFFFF', plain: true },
      ],
      ariaLabel: 'Wallet balance',
    });
    slotMap.set(4, {
      slot: 4,
      label: sellCategory === 'ores' ? 'ores' : 'drops',
      accent: sellCategory === 'ores' ? '#7DF9FF' : '#A5F3FF',
      bg: '#122234',
      border: sellCategory === 'ores' ? '#7DF9FF' : '#A5F3FF',
      icon: <Pickaxe className="h-4 w-4 text-[#7DF9FF]" />,
      lore: [
        { text: sellCategory === 'ores' ? 'Ores & Minerals' : 'Mob Drops', color: '#FFFFFF', bold: true },
        { text: 'Plain items only (skips notes & tools)', color: '#B0BEC5', plain: true },
        { text: 'Click any item to sell all', color: '#7DF9FF' },
      ],
      ariaLabel: 'Sell Shop category',
    });
    slotMap.set(5, {
      slot: 5,
      label: 'sell hand',
      accent: '#FFD166',
      bg: '#2A2310',
      border: '#FFD166',
      icon: <Store className="h-4 w-4 text-[#FFD166]" />,
      lore: [
        { text: 'Sells the stack in your main hand', color: '#B0BEC5', plain: true },
        { text: 'Click to sell hand', color: '#FFD166', bold: true },
      ],
      onClick: () => executeSale(undefined, true),
      ariaLabel: 'Sell hand stack',
    });

    visibleItems.forEach((item, idx) => {
      const slot = sellSlots[idx];
      if (slot === undefined) return;
      const payout = Math.round(item.owned * item.unitPrice * 100) / 100;
      slotMap.set(slot, {
        slot,
        label: item.owned > 0 ? `×${item.owned}` : '0',
        accent: item.owned > 0 ? '#55FF88' : '#64748B',
        bg: item.owned > 0 ? '#0F2520' : '#0B121C',
        border: item.owned > 0 ? '#55FF88' : '#334155',
        icon: <Gem className="h-3.5 w-3.5" style={{ color: item.owned > 0 ? '#5CE1FF' : '#475569' }} />,
        lore: [
          { text: item.name, color: item.owned > 0 ? '#FFFFFF' : '#B0BEC5', bold: true, plain: true },
          { text: `Price: $${formatNumber(item.unitPrice)} each`, color: '#5CE1FF', plain: true },
          { text: `In inventory: ${item.owned}`, color: item.owned > 0 ? '#55FF88' : '#B0BEC5', plain: true },
          ...(item.owned > 0
            ? [{ text: `Payout: $${formatNumber(payout)}`, color: '#55FF88', plain: true }]
            : []),
          { text: item.owned > 0 ? 'Click to sell all' : 'None in inventory', color: item.owned > 0 ? '#55FF88' : '#B0BEC5' },
        ],
        onClick: () => executeSale(item.id, false),
        ariaLabel: `Sell ${item.name}`,
      });
    });

    slotMap.set(39, {
      slot: 39,
      label: 'sell all',
      accent: '#55FF88',
      bg: '#0E2B1E',
      border: '#55FF88',
      icon: <Sparkles className="h-4 w-4 text-[#55FF88]" />,
      lore: [
        { text: 'Sells every sellable ore & drop', color: '#B0BEC5', plain: true },
        { text: 'in your inventory at once', color: '#B0BEC5', plain: true },
      ],
      onClick: () => executeSale(),
      ariaLabel: 'Sell all sellable items',
    });
    slotMap.set(41, {
      slot: 41,
      label: sellCategory === 'ores' ? 'drops →' : 'ores →',
      accent: '#7DF9FF',
      bg: '#10283D',
      border: '#7DF9FF',
      icon: <Repeat className="h-4 w-4 text-[#7DF9FF]" />,
      lore: [
        {
          text: `Switch to ${sellCategory === 'ores' ? 'Mob Drops' : 'Ores & Minerals'}`,
          color: '#FFFFFF',
          plain: true,
        },
      ],
      onClick: () => setSellCategory((c) => (c === 'ores' ? 'drops' : 'ores')),
      ariaLabel: 'Switch sell category',
    });
  } else if (screen === 'DAILY') {
    const cycleDay = ((streak - 1) % 7) + 1;
    const daySlots = [19, 20, 21, 22, 23, 24, 25];

    slotMap.set(4, {
      slot: 4,
      label: `${streak}d`,
      accent: '#FFD166',
      bg: '#2A2310',
      border: '#FFD166',
      icon: <Flame className="h-4 w-4 text-[#FFD166]" />,
      lore: [
        { text: `Login Streak: ${streak} days`, color: '#FFD166', bold: true, plain: true },
        { text: `Cycle Day ${cycleDay} of 7`, color: '#A5F3FF', plain: true },
        { text: 'Every 30-day streak adds +$250 bonus!', color: '#55FF88', plain: true },
      ],
      ariaLabel: 'Login streak summary',
    });

    DAILY_REWARDS.forEach((tier, idx) => {
      const slot = daySlots[idx];
      const past = tier.day < cycleDay || (tier.day === cycleDay && claimedToday);
      const readyNow = tier.day === cycleDay && !claimedToday;
      slotMap.set(slot, {
        slot,
        label: `day ${tier.day}`,
        accent: past ? '#55FF88' : readyNow ? '#FFD166' : '#B0BEC5',
        bg: past ? '#0E281B' : readyNow ? '#33290E' : '#101A28',
        border: past ? '#55FF88' : readyNow ? '#FFD166' : '#334155',
        icon: past ? (
          <CalendarCheck className="h-4 w-4 text-[#55FF88]" />
        ) : (
          <Gift className="h-4 w-4" style={{ color: readyNow ? '#FFD166' : '#64748B' }} />
        ),
        lore: [
          { text: `Day ${tier.day}`, color: past ? '#55FF88' : readyNow ? '#FFD166' : '#FFFFFF', bold: true },
          { text: `» +$${tier.aurels}`, color: '#5CE1FF', plain: true },
          { text: `» +${tier.xp} XP`, color: '#55FF99', plain: true },
          ...(tier.day === 7
            ? [{ text: '» 30d streak bonus: +$250', color: '#FFD166', plain: true }]
            : []),
          { text: past ? 'Claimed' : readyNow ? 'Ready to claim!' : 'Locked', color: past ? '#55FF88' : readyNow ? '#FFD166' : '#B0BEC5' },
        ],
        onClick: readyNow ? claimDaily : undefined,
        ariaLabel: `Day ${tier.day} daily reward`,
      });
    });

    slotMap.set(31, {
      slot: 31,
      label: claimedToday ? 'claimed' : 'claim',
      accent: claimedToday ? '#B0BEC5' : '#55FF88',
      bg: claimedToday ? '#17202C' : '#0E2B1E',
      border: claimedToday ? '#475569' : '#55FF88',
      icon: <Sparkles className="h-4 w-4" style={{ color: claimedToday ? '#64748B' : '#55FF88' }} />,
      lore: [
        { text: claimedToday ? 'Already claimed today' : 'Claim today’s reward', color: claimedToday ? '#B0BEC5' : '#55FF88', bold: true },
        { text: claimedToday ? 'Resets at midnight (America/New_York)' : 'Direct wallet payout · 0% tax', color: '#A5F3FF', plain: true },
      ],
      onClick: claimDaily,
      ariaLabel: 'Claim today daily reward',
    });
  } else if (screen === 'HISTORY') {
    slotMap.set(2, {
      slot: 2,
      label: 'date filter',
      accent: '#7DF9FF',
      bg: '#102437',
      border: '#7DF9FF',
      icon: <Clock className="h-4 w-4 text-[#7DF9FF]" />,
      lore: [{ text: historyDate ? `Active: ${historyDate}` : 'Click to filter dd.MM.yyyy', color: '#B0BEC5', plain: true }],
      onClick: () =>
        openDialog({
          title: 'Date Filter',
          description: 'Filter your history by date (dd.MM.yyyy). Leave blank to show all dates.',
          label: 'Date',
          initial: historyDate,
          placeholder: '28.12.2026',
          onSubmit: (v) => setHistoryDate(v.trim()),
        }),
      ariaLabel: 'Filter history by date',
    });
    slotMap.set(4, {
      slot: 4,
      label: 'page 1',
      accent: '#FFFFFF',
      bg: '#122233',
      border: '#5CE1FF',
      icon: <BookOpen className="h-4 w-4 text-white" />,
      lore: [{ text: 'Personal history only — never visible to non-ops', color: '#A5F3FF', plain: true }],
      ariaLabel: 'History page summary',
    });
    slotMap.set(6, {
      slot: 6,
      label: historyFilter,
      accent: '#5CE1FF',
      bg: '#102437',
      border: '#5CE1FF',
      icon: <Filter className="h-4 w-4 text-[#5CE1FF]" />,
      lore: [{ text: 'Click to cycle all / coins / xp', color: '#B0BEC5', plain: true }],
      onClick: () => setHistoryFilter((c) => (c === 'all' ? 'coins' : c === 'coins' ? 'xp' : 'all')),
      ariaLabel: 'Cycle currency filter',
    });
    const slots = [10, 11, 12, 13, 14, 15, 16];
    filteredHistory.forEach((tx, i) => {
      const pos = tx.amount >= 0;
      slotMap.set(slots[i], {
        slot: slots[i],
        label: `${pos ? '+' : ''}${tx.amount}`,
        accent: pos ? '#55FF88' : '#FF6B6B',
        bg: pos ? '#0E281B' : '#2C1418',
        border: pos ? '#55FF88' : '#FF6B6B',
        lore: [
          { text: `${pos ? '+' : ''}${tx.amount} ${tx.currency.toUpperCase()}`, color: pos ? '#55FF88' : '#FF6B6B', bold: true, plain: true },
          { text: `Time: ${tx.time}`, color: '#7DF9FF', plain: true },
          ...(tx.tax > 0 ? [{ text: `Tax: -$${tx.tax}`, color: '#FF6B6B', plain: true }] : []),
          { text: `Balance: ${formatNumber(tx.before)} → ${formatNumber(tx.after)}`, color: '#FFFFFF', plain: true },
          { text: `Source: ${tx.source}`, color: '#5CE1FF', plain: true },
          { text: `Reason: ${tx.reason}`, color: '#A5F3FF', plain: true },
          ...(tx.noteId ? [{ text: `Legacy Note ID: ${tx.noteId}`, color: '#7DF9FF', plain: true }] : []),
        ],
        ariaLabel: `Transaction ${tx.id}`,
      });
    });
  } else if (screen === 'DIRECTORY') {
    slotMap.set(2, {
      slot: 2,
      label: 'search',
      accent: '#7DF9FF',
      bg: '#102437',
      border: '#7DF9FF',
      icon: <Search className="h-4 w-4 text-[#7DF9FF]" />,
      lore: [{ text: dirSearch ? `Filter: ${dirSearch}` : 'Search joined players by name', color: '#B0BEC5', plain: true }],
      onClick: () =>
        openDialog({
          title: 'Search Directory',
          description: 'Enter part of a player username. Leave empty to list everyone richest first.',
          label: 'Player Name',
          initial: dirSearch,
          placeholder: 'e.g. axlemonarc',
          onSubmit: (v) => setDirSearch(v.trim()),
        }),
      ariaLabel: 'Search directory',
    });
    slotMap.set(4, {
      slot: 4,
      label: 'richest',
      accent: '#FFFFFF',
      bg: '#122233',
      border: '#5CE1FF',
      icon: <Users className="h-4 w-4 text-white" />,
      lore: [{ text: 'Sorted by main currency (Aurel)', color: '#5CE1FF', plain: true }],
      ariaLabel: 'Sorted richest first',
    });
    const slots = [10, 11, 12, 13, 14, 15, 16];
    filteredDir.forEach((p, idx) => {
      slotMap.set(slots[idx], {
        slot: slots[idx],
        label: `#${idx + 1}`,
        accent: '#A5F3FF',
        bg: '#122638',
        border: idx === 0 ? '#7DF9FF' : '#355A7A',
        icon: <span className="text-[11px] font-bold text-[#A5F3FF]">{p.name.slice(0, 2).toUpperCase()}</span>,
        lore: [
          { text: `#${idx + 1} ${p.name}`, color: '#A5F3FF', bold: true, plain: true },
          { text: `» $${formatNumber(p.uuid === 'a01' ? balanceAurel : p.aurels)}`, color: '#5CE1FF', plain: true },
          { text: `» ${formatNumber(p.uuid === 'a01' ? balanceXp : p.xp)} XP`, color: '#55FF99', plain: true },
          { text: 'Click to open profile', color: '#FFFFFF' },
        ],
        onClick: () => {
          setSelectedUuid(p.uuid);
          setScreen('PROFILE_BALANCES');
        },
        ariaLabel: `Open profile for ${p.name}`,
      });
    });
  } else if (screen === 'PROFILE_BALANCES') {
    slotMap.set(4, {
      slot: 4,
      label: activePlayer.name.slice(0, 6),
      accent: '#A5F3FF',
      bg: '#122638',
      border: '#7DF9FF',
      icon: <span className="text-xs font-bold text-[#A5F3FF]">{activePlayer.name.slice(0, 2).toUpperCase()}</span>,
      lore: [
        { text: activePlayer.name, color: '#A5F3FF', bold: true, plain: true },
        { text: activePlayer.online ? 'Online' : 'Offline', color: activePlayer.online ? '#55FF88' : '#B0BEC5', plain: true },
      ],
      ariaLabel: `Profile of ${activePlayer.name}`,
    });
    slotMap.set(21, {
      slot: 21,
      label: `$${formatNumber(activePlayer.uuid === 'a01' ? balanceAurel : activePlayer.aurels)}`,
      accent: '#5CE1FF',
      bg: '#0E2438',
      border: '#5CE1FF',
      icon: <Coins className="h-4 w-4 text-[#5CE1FF]" />,
      lore: [
        { text: 'Wallet Balance', color: '#5CE1FF', bold: true },
        { text: `$${formatNumber(activePlayer.uuid === 'a01' ? balanceAurel : activePlayer.aurels)}`, color: '#FFFFFF', plain: true },
      ],
      ariaLabel: 'Aurel wallet balance',
    });
    slotMap.set(23, {
      slot: 23,
      label: `${formatNumber(activePlayer.uuid === 'a01' ? balanceXp : activePlayer.xp)} XP`,
      accent: '#55FF99',
      bg: '#0D291C',
      border: '#55FF99',
      icon: <Gem className="h-4 w-4 text-[#55FF99]" />,
      lore: [
        { text: 'Experience Points', color: '#55FF99', bold: true },
        { text: `${formatNumber(activePlayer.uuid === 'a01' ? balanceXp : activePlayer.xp)} XP`, color: '#FFFFFF', plain: true },
      ],
      ariaLabel: 'XP balance',
    });
    slotMap.set(31, {
      slot: 31,
      label: 'stats',
      accent: '#7DF9FF',
      bg: '#10283D',
      border: '#7DF9FF',
      icon: <FileText className="h-4 w-4 text-[#7DF9FF]" />,
      lore: [
        { text: 'Click to view extra stats', color: '#7DF9FF', bold: true },
        { text: 'First joined, last seen, streak, referrals', color: '#B0BEC5', plain: true },
        { text: 'Earned, spent, kills, distance, sales', color: '#B0BEC5', plain: true },
      ],
      onClick: () => setScreen('PROFILE_STATS'),
      ariaLabel: 'View extra player stats',
    });
    // Moved cleanly to slot 53 matching HomeMenu's Staff Records position
    if (activePlayer.uuid === 'a01') {
      slotMap.set(53, {
        slot: 53,
        label: 'my history',
        accent: '#5CE1FF',
        bg: '#0F2536',
        border: '#5CE1FF',
        icon: <BookOpen className="h-4 w-4 text-[#5CE1FF]" />,
        lore: [{ text: 'View your own transaction history', color: '#B0BEC5', plain: true }],
        onClick: () => setScreen('HISTORY'),
        ariaLabel: 'View my history',
      });
    } else if (isOp) {
      slotMap.set(53, {
        slot: 53,
        label: 'staff log',
        accent: '#FFD166',
        bg: '#2A2310',
        border: '#FFD166',
        icon: <Shield className="h-4 w-4 text-[#FFD166]" />,
        lore: [{ text: `Op access: audit ${activePlayer.name}`, color: '#FFD166', plain: true }],
        onClick: () => {
          setStaffSearch(activePlayer.name);
          setScreen('STAFF');
        },
        ariaLabel: `View staff ledger for ${activePlayer.name}`,
      });
    }
  } else if (screen === 'PROFILE_STATS') {
    const isSelf = activePlayer.uuid === 'a01';
    slotMap.set(4, {
      slot: 4,
      label: activePlayer.name.slice(0, 6),
      accent: '#A5F3FF',
      bg: '#122638',
      border: '#7DF9FF',
      icon: <span className="text-xs font-bold text-[#A5F3FF]">{activePlayer.name.slice(0, 2).toUpperCase()}</span>,
      lore: [{ text: `${activePlayer.name} — Extra Stats`, color: '#A5F3FF', plain: true }],
      ariaLabel: 'Player stats header',
    });
    const stats: Array<[number, string, string, string, React.ReactNode]> = [
      [11, 'first join', activePlayer.firstJoined, '#7DF9FF', <Clock className="h-4 w-4 text-[#7DF9FF]" />],
      [13, 'last seen', activePlayer.lastSeen, '#A5F3FF', <MapPin className="h-4 w-4 text-[#A5F3FF]" />],
      [15, 'streak', `${isSelf ? streak : activePlayer.streak}d`, '#FFD166', <Flame className="h-4 w-4 text-[#FFD166]" />],
      [20, 'earned', `$${formatNumber(activePlayer.totalEarned)}`, '#55FF88', <Coins className="h-4 w-4 text-[#55FF88]" />],
      [22, 'spent', `$${formatNumber(activePlayer.totalSpent)}`, '#FF6B6B', <Coins className="h-4 w-4 text-[#FF6B6B]" />],
      [24, 'referrals', `${activePlayer.referrals}`, '#5CE1FF', <Users className="h-4 w-4 text-[#5CE1FF]" />],
      [29, 'mob kills', formatNumber(activePlayer.mobKills), '#FFFFFF', <Sword className="h-4 w-4 text-white" />],
      [31, 'pvp kills', formatNumber(activePlayer.playerKills), '#FF6B6B', <Sword className="h-4 w-4 text-[#FF6B6B]" />],
      [33, 'distance', `${activePlayer.distanceKm} km`, '#7DF9FF', <Footprints className="h-4 w-4 text-[#7DF9FF]" />],
      [39, 'max sale', `$${formatNumber(isSelf ? biggestSale : activePlayer.biggestSale)}`, '#55FF88', <Gem className="h-4 w-4 text-[#55FF88]" />],
      [41, 'ores sold', formatNumber(isSelf ? oresSold : activePlayer.oresSold), '#5CE1FF', <Sparkles className="h-4 w-4 text-[#5CE1FF]" />],
    ];
    for (const [slot, label, val, color, icon] of stats) {
      slotMap.set(slot, {
        slot,
        label: val,
        accent: color,
        bg: '#101F30',
        border: color,
        icon,
        lore: [
          { text: label, color, bold: true },
          { text: val, color: '#FFFFFF', plain: true },
        ],
        ariaLabel: `${label}: ${val}`,
      });
    }
  } else if (screen === 'STAFF') {
    slotMap.set(2, {
      slot: 2,
      label: 'search',
      accent: '#FFD166',
      bg: '#2A2310',
      border: '#FFD166',
      icon: <Search className="h-4 w-4 text-[#FFD166]" />,
      lore: [{ text: staffSearch ? `Query: ${staffSearch}` : 'Player, source, reason, or legacy ID', color: '#B0BEC5', plain: true }],
      onClick: () =>
        openDialog({
          title: 'Search Staff Records',
          description: 'Filter global SQLite ledger by player name, source, reason, or legacy note ID.',
          label: 'Query',
          initial: staffSearch,
          placeholder: 'FriendlyWallet or DIAMOND',
          onSubmit: (v) => setStaffSearch(v.trim()),
        }),
      ariaLabel: 'Search staff records',
    });
    slotMap.set(4, {
      slot: 4,
      label: 'global',
      accent: '#FFFFFF',
      bg: '#1A1C26',
      border: '#FFD166',
      icon: <Shield className="h-4 w-4 text-[#FFD166]" />,
      lore: [{ text: 'Op-only ledger view', color: '#FFD166' }],
      ariaLabel: 'Global staff ledger',
    });
    slotMap.set(6, {
      slot: 6,
      label: 'date',
      accent: '#7DF9FF',
      bg: '#102437',
      border: '#7DF9FF',
      icon: <Clock className="h-4 w-4 text-[#7DF9FF]" />,
      lore: [{ text: historyDate || 'Filter by dd.MM.yyyy', color: '#B0BEC5', plain: true }],
      onClick: () =>
        openDialog({
          title: 'Staff Date Filter',
          description: 'Enter dd.MM.yyyy (or clear to see all dates).',
          label: 'Date',
          initial: historyDate,
          placeholder: '28.12.2026',
          onSubmit: (v) => setHistoryDate(v.trim()),
        }),
      ariaLabel: 'Filter staff records by date',
    });
    const slots = [10, 11, 12, 13, 14, 15, 16];
    filteredStaff.forEach((tx, i) => {
      const pos = tx.amount >= 0;
      slotMap.set(slots[i], {
        slot: slots[i],
        label: tx.player.slice(0, 5),
        accent: pos ? '#55FF88' : '#FF6B6B',
        bg: pos ? '#0E281B' : '#2C1418',
        border: pos ? '#55FF88' : '#FF6B6B',
        lore: [
          { text: `${tx.player} · ${pos ? '+' : ''}${tx.amount} ${tx.currency}`, color: pos ? '#55FF88' : '#FF6B6B', bold: true, plain: true },
          { text: `Source: ${tx.source}`, color: '#5CE1FF', plain: true },
          { text: `Reason: ${tx.reason}`, color: '#A5F3FF', plain: true },
          ...(tx.noteId ? [{ text: `Legacy Note ID: ${tx.noteId}`, color: '#7DF9FF', plain: true }] : []),
        ],
        ariaLabel: `Audit record for ${tx.player}`,
      });
    });
  }

  const tabs: Array<{ id: Screen; label: string }> = [
    { id: 'HOME', label: 'Home' },
    { id: 'WITHDRAW_SELECT', label: 'Withdraw' },
    { id: 'SELL', label: 'Sell Shop' },
    { id: 'DAILY', label: 'Daily' },
    { id: 'HISTORY', label: 'History' },
    { id: 'DIRECTORY', label: 'Directory' },
    { id: 'PROFILE_BALANCES', label: 'Profile' },
    ...(isOp ? [{ id: 'STAFF' as Screen, label: 'Staff' }] : []),
  ];

  const screenTitleMap: Record<Screen, string> = {
    HOME: 'home',
    WITHDRAW_SELECT: 'withdraw',
    WITHDRAW_DETAIL: currency === 'coins' ? 'aurel notes' : 'xp notes',
    SELL: 'sell shop',
    DAILY: 'daily rewards',
    HISTORY: 'history',
    DIRECTORY: 'directory',
    PROFILE_BALANCES: 'profile',
    PROFILE_STATS: 'stats',
    STAFF: 'staff records',
  };

  return (
    <div className="space-y-6">
      {/* Screen switcher + Role toggle */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap gap-1.5">
          {tabs.map((t) => {
            const active =
              screen === t.id ||
              (t.id === 'WITHDRAW_SELECT' && screen === 'WITHDRAW_DETAIL') ||
              (t.id === 'PROFILE_BALANCES' && screen === 'PROFILE_STATS');
            return (
              <button
                key={t.id}
                onClick={() => setScreen(t.id)}
                className={`rounded-md px-3 py-1.5 text-sm font-medium transition ${
                  active
                    ? 'bg-[#5CE1FF]/20 text-[#7DF9FF] ring-1 ring-[#5CE1FF]/50'
                    : 'bg-[#101A28] text-[#B0BEC5] hover:bg-[#162538] hover:text-white'
                }`}
              >
                {t.label}
              </button>
            );
          })}
        </div>
        <button
          onClick={() => {
            setIsOp((v) => !v);
            if (isOp && screen === 'STAFF') setScreen('HOME');
          }}
          className={`rounded-md px-3 py-1.5 text-xs font-medium transition ring-1 ${
            isOp
              ? 'bg-[#FFD166]/10 text-[#FFD166] ring-[#FFD166]/40'
              : 'bg-[#101A28] text-[#B0BEC5] ring-white/10'
          }`}
        >
          Viewing as: {isOp ? 'Op (Slot 53 Staff)' : 'Regular Player'}
        </button>
      </div>

      {/* Main layout: 6x9 Chest Inventory + Lore Inspector */}
      <div className="grid gap-6 lg:grid-cols-[1fr_290px]">
        <div className="rounded-xl border border-[#5CE1FF]/25 bg-[#0C1521]/95 p-4 sm:p-5 shadow-2xl">
          <div className="mb-3 flex items-center justify-between border-b border-white/10 pb-2.5">
            <div className="text-sm sm:text-base font-semibold tracking-wide">
              <span className="fw-gradient-text font-bold">{fmt('FRIENDLY WALLET')}</span>
              <span className="mx-2 text-[#5CE1FF]">·</span>
              <span className="text-white">{fmt(screenTitleMap[screen])}</span>
            </div>
            <span className="font-mono text-xs text-[#A5F3FF]">54 slots (6×9)</span>
          </div>

          <div className="overflow-x-auto pb-1">
            <div className="grid min-w-[490px] grid-cols-9 gap-1.5">
              {Array.from({ length: 54 }, (_, i) => {
                const row = Math.floor(i / 9);
                const col = i % 9;
                const isBorder = row === 0 || row === 5 || col === 0 || col === 8;
                const def = slotMap.get(i);
                if (def) {
                  return (
                    <button
                      key={i}
                      type="button"
                      aria-label={def.ariaLabel}
                      onMouseEnter={() => setHovered(def)}
                      onFocus={() => setHovered(def)}
                      onClick={() => def.onClick?.()}
                      style={{
                        background: def.bg,
                        borderColor: def.border ?? 'rgba(92,225,255,0.45)',
                      }}
                      className="group relative flex aspect-square flex-col items-center justify-center rounded-md border p-1 text-center transition hover:scale-[1.04] hover:brightness-110 focus:outline-none focus:ring-2 focus:ring-[#7DF9FF]"
                    >
                      {def.icon && <div className="mb-0.5">{def.icon}</div>}
                      <span
                        className="truncate max-w-full text-[9px] font-semibold leading-tight"
                        style={{ color: def.accent ?? '#FFFFFF' }}
                      >
                        {fmt(def.label)}
                      </span>
                      <span className="sr-only">slot {i}</span>
                    </button>
                  );
                }
                return (
                  <div
                    key={i}
                    className={`flex aspect-square items-center justify-center rounded-md border font-mono text-[9px] ${
                      isBorder
                        ? (row + col) % 2 === 0
                          ? 'border-[#06B6D4]/30 bg-[#0B2A36]/55 text-[#5CE1FF]/35'
                          : 'border-[#1E90FF]/30 bg-[#0D213B]/55 text-[#60A5FA]/35'
                        : 'border-white/5 bg-[#070B12]/70 text-white/10'
                    }`}
                    title={`Slot ${i}`}
                  >
                    {i}
                  </div>
                );
              })}
            </div>
          </div>

          {toast && (
            <div className="mt-4 flex items-center justify-between gap-2 rounded-lg border border-[#5CE1FF]/30 bg-[#0E2436]/80 px-3.5 py-2.5 text-xs text-[#E2F1FF]">
              <span>
                <span className="fw-gradient-text font-bold">{fmt('FRIENDLY: NEW ERA')}</span>
                <span className="mx-1.5 text-[#5CE1FF]">»</span>
                <span>{toast}</span>
              </span>
              <button
                onClick={() => setToast(null)}
                className="text-[#B0BEC5] hover:text-white"
                aria-label="Dismiss message"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
          )}
        </div>

        {/* Side Tooltip / Item Lore Panel */}
        <aside className="flex flex-col justify-between rounded-xl border border-white/10 bg-[#0D1624] p-4">
          <div>
            <div className="mb-3 flex items-center justify-between border-b border-white/10 pb-2">
              <span className="text-xs font-semibold uppercase tracking-wider text-white">
                {hovered ? `Slot #${hovered.slot} Lore` : 'Item Inspector'}
              </span>
              <span className="font-mono text-[11px] text-[#7DF9FF]">
                {smallCaps ? 'Java' : 'Bedrock'}
              </span>
            </div>

            {hovered ? (
              <div className="rounded-lg border border-[#5CE1FF]/25 bg-[#070C14] p-3.5 font-mono text-xs leading-relaxed">
                {(hovered.lore ?? [{ text: hovered.label, color: '#FFFFFF' }]).map((line, idx) => (
                  <div
                    key={idx}
                    className={line.bold ? 'font-bold' : ''}
                    style={{ color: line.color ?? '#B0BEC5' }}
                  >
                    {line.plain ? line.text : fmt(line.text)}
                  </div>
                ))}
              </div>
            ) : (
              <p className="text-xs leading-relaxed text-[#B0BEC5]">
                Hover or click any slot in the chest menu to preview its exact Adventure lore, small-caps formatting, Sell Shop payouts, and Daily Rewards.
              </p>
            )}
          </div>

          <div className="mt-5 space-y-2 border-t border-white/10 pt-4 text-xs text-[#B0BEC5]">
            <div className="flex justify-between">
              <span>Sample Aurel</span>
              <span className="font-mono text-[#5CE1FF]">${formatNumber(balanceAurel)}</span>
            </div>
            <div className="flex justify-between">
              <span>Sample XP</span>
              <span className="font-mono text-[#55FF99]">{formatNumber(balanceXp)} XP</span>
            </div>
            <div className="flex justify-between">
              <span>Login Streak</span>
              <span className="font-mono text-[#FFD166]">{streak} days</span>
            </div>
            <div className="flex justify-between">
              <span>Ores Sold</span>
              <span className="font-mono text-[#A5F3FF]">{formatNumber(oresSold)}</span>
            </div>
            <div className="pt-2 text-[11px] text-[#B0BEC5]/80">
              Fixed slots: <span className="font-mono text-white">45</span> Back ·{' '}
              <span className="font-mono text-white">49</span> Close ·{' '}
              <span className="font-mono text-white">53</span> Staff/History
            </div>
          </div>
        </aside>
      </div>

      {/* Simulated Paper 1.21.11 Dialog Modal */}
      {dialog && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4 backdrop-blur-sm"
          role="dialog"
          aria-modal="true"
          aria-labelledby="fw-dialog-title"
        >
          <div className="w-full max-w-md rounded-xl border border-[#5CE1FF]/40 bg-[#0E1826] p-5 shadow-2xl">
            <h3 id="fw-dialog-title" className="text-lg font-bold fw-gradient-text">
              {fmt(dialog.title)}
            </h3>
            <p className="mt-1.5 text-sm text-[#B0BEC5]">{dialog.description}</p>
            <label className="mt-4 block text-xs font-medium text-[#A5F3FF]">
              {fmt(dialog.label)}
              <input
                autoFocus
                type="text"
                value={dialogInput}
                onChange={(e) => setDialogInput(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    dialog.onSubmit(dialogInput);
                    setDialog(null);
                  }
                }}
                placeholder={dialog.placeholder}
                className="mt-1.5 w-full rounded-md border border-[#5CE1FF]/35 bg-[#08101A] px-3 py-2 font-mono text-sm text-white placeholder-[#B0BEC5]/50 focus:border-[#7DF9FF] focus:outline-none"
              />
            </label>
            <p className="mt-2 text-[11px] text-[#B0BEC5]">
              Paper 1.21.11 native Dialog (no glass panes). Auto-translated to Bedrock forms via Geyser.
            </p>
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setDialog(null)}
                className="rounded-md border border-white/10 bg-[#142030] px-4 py-1.5 text-sm text-[#FF6B6B] hover:bg-[#1E2C40]"
              >
                {fmt('cancel')}
              </button>
              <button
                type="button"
                onClick={() => {
                  dialog.onSubmit(dialogInput);
                  setDialog(null);
                }}
                className="rounded-md bg-[#55FF88]/20 px-4 py-1.5 text-sm font-semibold text-[#55FF88] ring-1 ring-[#55FF88]/40 hover:bg-[#55FF88]/30"
              >
                {fmt('confirm')}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
