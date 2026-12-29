import JSZip from 'jszip';

import readme from '../../friendlywallet/README.md?raw';
import settingsGradle from '../../friendlywallet/settings.gradle.kts?raw';
import gradleProps from '../../friendlywallet/gradle.properties?raw';
import buildGradle from '../../friendlywallet/build.gradle.kts?raw';
import ghWorkflow from '../../friendlywallet/.github/workflows/build.yml?raw';
import pluginYml from '../../friendlywallet/src/main/resources/plugin.yml?raw';
import configYml from '../../friendlywallet/src/main/resources/config.yml?raw';
import sellYml from '../../friendlywallet/src/main/resources/sell.yml?raw';

import mainJava from '../../friendlywallet/src/main/java/com/friendlywallet/FriendlyWallet.java?raw';
import apiJava from '../../friendlywallet/src/main/java/com/friendlywallet/api/FriendlyWalletAPI.java?raw';
import cmdJava from '../../friendlywallet/src/main/java/com/friendlywallet/command/FriendlyWalletCommand.java?raw';

import currencyBackend from '../../friendlywallet/src/main/java/com/friendlywallet/currency/CurrencyBackend.java?raw';
import currencyConfig from '../../friendlywallet/src/main/java/com/friendlywallet/currency/CurrencyConfig.java?raw';
import currencyManager from '../../friendlywallet/src/main/java/com/friendlywallet/currency/CurrencyManager.java?raw';
import denomCalc from '../../friendlywallet/src/main/java/com/friendlywallet/currency/DenominationCalculator.java?raw';
import noteFactory from '../../friendlywallet/src/main/java/com/friendlywallet/currency/NoteFactory.java?raw';
import noteInfo from '../../friendlywallet/src/main/java/com/friendlywallet/currency/NoteInfo.java?raw';
import noteTier from '../../friendlywallet/src/main/java/com/friendlywallet/currency/NoteTier.java?raw';
import noteValidator from '../../friendlywallet/src/main/java/com/friendlywallet/currency/NoteValidator.java?raw';
import taxConfig from '../../friendlywallet/src/main/java/com/friendlywallet/currency/TaxConfig.java?raw';

import dialogManager from '../../friendlywallet/src/main/java/com/friendlywallet/dialog/DialogManager.java?raw';
import econBridge from '../../friendlywallet/src/main/java/com/friendlywallet/economy/EconomyBridge.java?raw';
import econEventBridge from '../../friendlywallet/src/main/java/com/friendlywallet/economy/EconomyEventBridge.java?raw';
import tagRegistry from '../../friendlywallet/src/main/java/com/friendlywallet/economy/TagRegistry.java?raw';

import menuHolder from '../../friendlywallet/src/main/java/com/friendlywallet/gui/MenuHolder.java?raw';
import menuTheme from '../../friendlywallet/src/main/java/com/friendlywallet/gui/MenuTheme.java?raw';
import homeMenu from '../../friendlywallet/src/main/java/com/friendlywallet/gui/HomeMenu.java?raw';
import withdrawMenu from '../../friendlywallet/src/main/java/com/friendlywallet/gui/WithdrawMenu.java?raw';
import historyMenu from '../../friendlywallet/src/main/java/com/friendlywallet/gui/HistoryMenu.java?raw';
import directoryMenu from '../../friendlywallet/src/main/java/com/friendlywallet/gui/DirectoryMenu.java?raw';
import profileMenu from '../../friendlywallet/src/main/java/com/friendlywallet/gui/ProfileMenu.java?raw';
import staffMenu from '../../friendlywallet/src/main/java/com/friendlywallet/gui/StaffMenu.java?raw';
import sellManager from '../../friendlywallet/src/main/java/com/friendlywallet/sell/SellManager.java?raw';
import sellMenu from '../../friendlywallet/src/main/java/com/friendlywallet/gui/SellMenu.java?raw';
import dailyManager from '../../friendlywallet/src/main/java/com/friendlywallet/daily/DailyRewardManager.java?raw';
import dailyMenu from '../../friendlywallet/src/main/java/com/friendlywallet/gui/DailyMenu.java?raw';

import menuListener from '../../friendlywallet/src/main/java/com/friendlywallet/listener/MenuListener.java?raw';
import noteListener from '../../friendlywallet/src/main/java/com/friendlywallet/listener/NoteListener.java?raw';
import lifecycleListener from '../../friendlywallet/src/main/java/com/friendlywallet/listener/PlayerLifecycleListener.java?raw';

import profileRecord from '../../friendlywallet/src/main/java/com/friendlywallet/storage/PlayerProfileRecord.java?raw';
import txRecord from '../../friendlywallet/src/main/java/com/friendlywallet/storage/TransactionRecord.java?raw';
import sqliteDb from '../../friendlywallet/src/main/java/com/friendlywallet/storage/SqliteDatabase.java?raw';

import amountUtil from '../../friendlywallet/src/main/java/com/friendlywallet/util/AmountUtil.java?raw';
import expUtil from '../../friendlywallet/src/main/java/com/friendlywallet/util/ExperienceUtil.java?raw';
import smallCaps from '../../friendlywallet/src/main/java/com/friendlywallet/util/SmallCaps.java?raw';
import textUtil from '../../friendlywallet/src/main/java/com/friendlywallet/util/TextUtil.java?raw';

import psBridge from '../../friendlywallet/primeseller-addon/FriendlyWalletBridge.java?raw';
import psGuide from '../../friendlywallet/primeseller-addon/PATCH_GUIDE.md?raw';

export interface ProjectFile {
  path: string;
  group: 'Build & GitHub' | 'Config & Resources' | 'Core & API' | 'Currencies & Notes' | 'Economy & Dialogs' | 'Menus & Listeners' | 'Storage & Utils' | 'PrimeSeller Kit';
  content: string;
}

export const PROJECT_FILES: ProjectFile[] = [
  { path: '.github/workflows/build.yml', group: 'Build & GitHub', content: ghWorkflow },
  { path: 'build.gradle.kts', group: 'Build & GitHub', content: buildGradle },
  { path: 'settings.gradle.kts', group: 'Build & GitHub', content: settingsGradle },
  { path: 'gradle.properties', group: 'Build & GitHub', content: gradleProps },
  { path: 'README.md', group: 'Build & GitHub', content: readme },

  { path: 'src/main/resources/plugin.yml', group: 'Config & Resources', content: pluginYml },
  { path: 'src/main/resources/config.yml', group: 'Config & Resources', content: configYml },
  { path: 'src/main/resources/sell.yml', group: 'Config & Resources', content: sellYml },

  { path: 'src/main/java/com/friendlywallet/api/FriendlyWalletAPI.java', group: 'Core & API', content: apiJava },
  { path: 'src/main/java/com/friendlywallet/FriendlyWallet.java', group: 'Core & API', content: mainJava },
  { path: 'src/main/java/com/friendlywallet/command/FriendlyWalletCommand.java', group: 'Core & API', content: cmdJava },

  { path: 'src/main/java/com/friendlywallet/currency/CurrencyBackend.java', group: 'Currencies & Notes', content: currencyBackend },
  { path: 'src/main/java/com/friendlywallet/currency/CurrencyConfig.java', group: 'Currencies & Notes', content: currencyConfig },
  { path: 'src/main/java/com/friendlywallet/currency/CurrencyManager.java', group: 'Currencies & Notes', content: currencyManager },
  { path: 'src/main/java/com/friendlywallet/currency/DenominationCalculator.java', group: 'Currencies & Notes', content: denomCalc },
  { path: 'src/main/java/com/friendlywallet/currency/NoteTier.java', group: 'Currencies & Notes', content: noteTier },
  { path: 'src/main/java/com/friendlywallet/currency/NoteInfo.java', group: 'Currencies & Notes', content: noteInfo },
  { path: 'src/main/java/com/friendlywallet/currency/NoteValidator.java', group: 'Currencies & Notes', content: noteValidator },
  { path: 'src/main/java/com/friendlywallet/currency/NoteFactory.java', group: 'Currencies & Notes', content: noteFactory },
  { path: 'src/main/java/com/friendlywallet/currency/TaxConfig.java', group: 'Currencies & Notes', content: taxConfig },

  { path: 'src/main/java/com/friendlywallet/economy/TagRegistry.java', group: 'Economy & Dialogs', content: tagRegistry },
  { path: 'src/main/java/com/friendlywallet/economy/EconomyBridge.java', group: 'Economy & Dialogs', content: econBridge },
  { path: 'src/main/java/com/friendlywallet/economy/EconomyEventBridge.java', group: 'Economy & Dialogs', content: econEventBridge },
  { path: 'src/main/java/com/friendlywallet/dialog/DialogManager.java', group: 'Economy & Dialogs', content: dialogManager },

  { path: 'src/main/java/com/friendlywallet/gui/MenuHolder.java', group: 'Menus & Listeners', content: menuHolder },
  { path: 'src/main/java/com/friendlywallet/gui/MenuTheme.java', group: 'Menus & Listeners', content: menuTheme },
  { path: 'src/main/java/com/friendlywallet/gui/HomeMenu.java', group: 'Menus & Listeners', content: homeMenu },
  { path: 'src/main/java/com/friendlywallet/gui/WithdrawMenu.java', group: 'Menus & Listeners', content: withdrawMenu },
  { path: 'src/main/java/com/friendlywallet/gui/HistoryMenu.java', group: 'Menus & Listeners', content: historyMenu },
  { path: 'src/main/java/com/friendlywallet/gui/DirectoryMenu.java', group: 'Menus & Listeners', content: directoryMenu },
  { path: 'src/main/java/com/friendlywallet/gui/ProfileMenu.java', group: 'Menus & Listeners', content: profileMenu },
  { path: 'src/main/java/com/friendlywallet/gui/StaffMenu.java', group: 'Menus & Listeners', content: staffMenu },
  { path: 'src/main/java/com/friendlywallet/sell/SellManager.java', group: 'Menus & Listeners', content: sellManager },
  { path: 'src/main/java/com/friendlywallet/gui/SellMenu.java', group: 'Menus & Listeners', content: sellMenu },
  { path: 'src/main/java/com/friendlywallet/daily/DailyRewardManager.java', group: 'Menus & Listeners', content: dailyManager },
  { path: 'src/main/java/com/friendlywallet/gui/DailyMenu.java', group: 'Menus & Listeners', content: dailyMenu },
  { path: 'src/main/java/com/friendlywallet/listener/MenuListener.java', group: 'Menus & Listeners', content: menuListener },
  { path: 'src/main/java/com/friendlywallet/listener/NoteListener.java', group: 'Menus & Listeners', content: noteListener },
  { path: 'src/main/java/com/friendlywallet/listener/PlayerLifecycleListener.java', group: 'Menus & Listeners', content: lifecycleListener },

  { path: 'src/main/java/com/friendlywallet/storage/PlayerProfileRecord.java', group: 'Storage & Utils', content: profileRecord },
  { path: 'src/main/java/com/friendlywallet/storage/TransactionRecord.java', group: 'Storage & Utils', content: txRecord },
  { path: 'src/main/java/com/friendlywallet/storage/SqliteDatabase.java', group: 'Storage & Utils', content: sqliteDb },
  { path: 'src/main/java/com/friendlywallet/util/AmountUtil.java', group: 'Storage & Utils', content: amountUtil },
  { path: 'src/main/java/com/friendlywallet/util/ExperienceUtil.java', group: 'Storage & Utils', content: expUtil },
  { path: 'src/main/java/com/friendlywallet/util/SmallCaps.java', group: 'Storage & Utils', content: smallCaps },
  { path: 'src/main/java/com/friendlywallet/util/TextUtil.java', group: 'Storage & Utils', content: textUtil },

  { path: 'primeseller-addon/FriendlyWalletBridge.java', group: 'PrimeSeller Kit', content: psBridge },
  { path: 'primeseller-addon/PATCH_GUIDE.md', group: 'PrimeSeller Kit', content: psGuide },
];

export const API_FILE_CONTENT = apiJava;
export const PRIMESELLER_BRIDGE_CONTENT = psBridge;

export async function downloadFriendlyWalletZip(): Promise<void> {
  const zip = new JSZip();
  for (const file of PROJECT_FILES) {
    zip.file(file.path, file.content);
  }
  const blob = await zip.generateAsync({ type: 'blob' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = 'FriendlyWallet-paper-1.21.11.zip';
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
