import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';

const path = new URL('../app/src/main/assets/assets/calculator.js', import.meta.url);
const source = readFileSync(path, 'utf8');
const { evaluateCalculation: calculate } = await import('data:text/javascript,' + encodeURIComponent(source));

test('la calculatrice respecte les priorités, les parenthèses et les nombres négatifs', () => {
  assert.equal(calculate('7 + 3 × 2'), 13);
  assert.equal(calculate('(7 + 3) × 2'), 20);
  assert.equal(calculate('8 ÷ 4 ÷ 2'), 1);
  assert.equal(calculate('-(2 + 3) * -2'), 10);
});

test('les décimales et les pourcentages permettent de vérifier les métriques', () => {
  assert.equal(calculate('18 ÷ 30'), 0.6);
  assert.equal(calculate('18 ÷ 30 × 100'), 60);
  assert.equal(calculate('35 × 80%'), 28);
  assert.ok(Math.abs(calculate('36 ÷ (36 + 12 + 4) × 100') - 69.23076923076923) < 1e-10);
  assert.ok(Math.abs(calculate('1 − 0,2') - 0.8) < 1e-12);
  assert.equal(calculate('1e-7 * 1e7'), 1);
});

test('les calculs invalides produisent des erreurs explicites', () => {
  assert.throws(() => calculate('4 / (2 - 2)'), /Division par zéro/);
  assert.throws(() => calculate('(2 + 3'), /parenthèses/);
  assert.throws(() => calculate('2 +'), /opérations/);
  assert.throws(() => calculate('1e308 * 10'), /hors limites/);
  assert.throws(() => calculate('x + 3'), /nombres/);
  assert.throws(() => calculate('1 2'), /nombres/);
  assert.throws(() => calculate('18%30'), /opérations/);
});
