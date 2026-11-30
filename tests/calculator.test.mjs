import assert from 'node:assert/strict';
import { test } from 'node:test';
import { evaluateCalculation as calculate } from '../app/src/main/assets/assets/calculator.js';

test('la calculatrice respecte les priorités, les parenthèses et les nombres négatifs', () => {
  assert.equal(calculate('7 + 3 × 2'), 13);
  assert.equal(calculate('(7 + 3) × 2'), 20);
  assert.equal(calculate('8 ÷ 4 ÷ 2'), 1);
  assert.equal(calculate('-(2 + 3) * -2'), 10);
  assert.equal(calculate('  +3  -  10 '), -7);
  assert.equal(calculate('-3 + 10'), 7);
});

test('les décimales et les pourcentages permettent de vérifier les métriques', () => {
  assert.equal(calculate('18 ÷ 30'), 0.6);
  assert.equal(calculate('18 ÷ 30 × 100'), 60);
  assert.equal(calculate('35 × 80%'), 28);
  assert.ok(Math.abs(calculate('36 ÷ (36 + 12 + 4) × 100') - 69.23076923076923) < 1e-10);
  assert.ok(Math.abs(calculate('1 − 0,2') - 0.8) < 1e-12);
  assert.equal(calculate('1e-7 * 1e7'), 1);
  assert.equal(calculate('.25 + 1.125 + 2.'), 3.375);
  assert.equal(calculate('2 * 0'), 0);
});

test('les calculs invalides produisent des erreurs explicites', () => {
  assert.throws(() => calculate('4 / (2 - 2)'), /Division par zéro/);
  assert.throws(() => calculate('(2 + 3'), /parenthèses/);
  assert.throws(() => calculate('2 +'), /opérations/);
  assert.throws(() => calculate('1e308 * 10'), /hors limites/);
  assert.throws(() => calculate('x + 3'), /nombres/);
  assert.throws(() => calculate('1 2'), /nombres/);
  assert.throws(() => calculate('18%30'), /opérations/);
  assert.throws(() => calculate(''), /opérations/);
  assert.throws(() => calculate('4 * / 2'), /opérations/);
});
