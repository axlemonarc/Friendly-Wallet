import test from 'node:test';
import assert from 'node:assert/strict';
import {
  autoSplitDenominations,
  buildStripedDivider,
  calculateDepositTax,
  interpolateHexColors,
  parseShorthandAmount,
  resolveNoteDisplayName,
  toSmallCaps,
  totalNotesCount,
} from './economy';

test('calculateDepositTax applies 15% floor tax for Aurels', () => {
  const r = calculateDepositTax(100, 15);
  assert.equal(r.gross, 100);
  assert.equal(r.taxAmount, 15);
  assert.equal(r.net, 85);

  const small = calculateDepositTax(1, 15);
  assert.equal(small.taxAmount, 0);
  assert.equal(small.net, 1);

  const zero = calculateDepositTax(0, 15);
  assert.equal(zero.net, 0);
});

test('autoSplitDenominations splits Aurel and XP amounts cleanly', () => {
  const aurelDenoms = [1, 5, 10, 20, 50, 100, 500, 1000];
  const split = autoSplitDenominations(1786, aurelDenoms);
  assert.deepEqual(split, [
    { value: 1000, count: 1 },
    { value: 500, count: 1 },
    { value: 100, count: 2 },
    { value: 50, count: 1 },
    { value: 20, count: 1 },
    { value: 10, count: 1 },
    { value: 5, count: 1 },
    { value: 1, count: 1 },
  ]);
  assert.equal(totalNotesCount(split), 9);

  const xpSplit = autoSplitDenominations(75, [1, 10, 30, 100]);
  assert.deepEqual(xpSplit, [
    { value: 30, count: 2 },
    { value: 10, count: 1 },
    { value: 1, count: 5 },
  ]);
});

test('parseShorthandAmount handles plain and shorthand whole numbers', () => {
  assert.equal(parseShorthandAmount('1000'), 1000);
  assert.equal(parseShorthandAmount('1.5k'), 1500);
  assert.equal(parseShorthandAmount('2K'), 2000);
  assert.equal(parseShorthandAmount('1,250'), 1250);
  assert.equal(parseShorthandAmount('0'), null);
  assert.equal(parseShorthandAmount('-50'), null);
  assert.equal(parseShorthandAmount('1.0005k'), null);
  assert.equal(parseShorthandAmount('abc'), null);
});

test('toSmallCaps preserves digits and supports Bedrock plain toggle', () => {
  assert.equal(toSmallCaps('Profile 2026', true), 'ᴘʀᴏꜰɪʟᴇ 2026');
  assert.equal(toSmallCaps('Profile 2026', false), 'Profile 2026');
});

test('banknote styling helpers compute gradients, striped dividers, and bill names', () => {
  const grad = interpolateHexColors('$10', '#000000', '#FFFFFF');
  assert.equal(grad.length, 3);
  assert.equal(grad[0].color, '#000000');
  assert.equal(grad[1].color, '#808080');
  assert.equal(grad[2].color, '#FFFFFF');

  const stripes = buildStripedDivider('━━━━━━', '#E2E8F0', '#334155');
  assert.deepEqual(stripes, [
    { text: '━━', color: '#E2E8F0' },
    { text: '━━', color: '#334155' },
    { text: '━━', color: '#E2E8F0' },
  ]);

  assert.equal(
    resolveNoteDisplayName({
      displayName: '',
      formattedValue: '$1',
      currencyName: 'Aurel',
      typeLabel: 'Note',
      tierLabel: 'Emerald Series',
    }),
    'Aurel Note',
  );
  assert.equal(
    resolveNoteDisplayName({
      displayName: '%label% Bill',
      formattedValue: '$1',
      currencyName: 'Aurel',
      typeLabel: 'Note',
      tierLabel: 'Emerald Series',
    }),
    'Emerald Series Bill',
  );
});
