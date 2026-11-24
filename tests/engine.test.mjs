import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';

const assets = new URL('../app/src/main/assets/', import.meta.url);
const { chapters, exam, questions } = JSON.parse(readFileSync(new URL('study-content.json', assets), 'utf8'));
const source = readFileSync(new URL('assets/engine.js', assets), 'utf8');
const { isCorrect, makeSession, mockQuestions, scoreSession } = await import('data:text/javascript,' + encodeURIComponent(source));
const byId = new Map(questions.map(question => [question.id, question]));

test('chaque question est rattachée à une fiche et a un corrigé valide', () => {
  assert.equal(chapters.length, 7);
  assert.equal(byId.size, questions.length);
  assert.equal(new Set(questions.map(question => question.prompt)).size, questions.length);
  for (const question of questions) {
    assert.ok(chapters.some(chapter => chapter.id === question.chapter));
    assert.equal(question.objective.split('.')[0], String(question.chapter));
    assert.ok(question.explanation.trim());
    assert.ok(question.choices.length >= 4);
    assert.ok([1, 2].includes(question.correct.length));
    assert.equal(new Set(question.correct).size, question.correct.length);
    assert.ok(question.correct.every(index => Number.isInteger(index) && index >= 0 && index < question.choices.length));
  }
});

test('chaque chapitre propose des fiches express sourcées et complètes', () => {
  for (const chapter of chapters) {
    assert.ok(chapter.revisionCards.length >= 2);
    for (const card of chapter.revisionCards) {
      assert.ok(card.section.startsWith(chapter.id + '.'));
      assert.ok(card.title.trim());
      assert.ok(card.points.length >= 2);
      assert.ok(card.points.every(point => point.trim()));
      assert.ok(card.example.trim());
      assert.ok(card.pitfall.trim());
    }
  }
});

test('un examen tire 40 questions distinctes et respecte les 44 points du barème', () => {
  for (let attempt = 0; attempt < 20; attempt++) {
    const selection = mockQuestions(questions, exam.distribution);
    assert.equal(selection.length, 40);
    assert.equal(new Set(selection.map(question => question.id)).size, 40);
    assert.equal(selection.reduce((total, question) => total + question.points, 0), 44);
    for (const [index, [k2, k3]] of exam.distribution.entries()) {
      assert.equal(selection.filter(question => question.chapter === index + 1 && question.level === 'K2').length, k2);
      assert.equal(selection.filter(question => question.chapter === index + 1 && question.level === 'K3').length, k3);
    }
  }
});

test('les réponses multiples sont corrigées indépendamment de l’ordre des choix', () => {
  const question = questions.find(item => item.correct.length === 2 && item.points === 2);
  const [first, second] = question.correct;
  assert.equal(isCorrect(question, [second, first]), true);
  assert.equal(isCorrect(question, [first]), false);
  const session = makeSession([question], exam.extendedMinutes, 10_000);
  assert.equal(session.deadline, 4_510_000);
  session.responses[question.id] = [first];
  assert.deepEqual(scoreSession(session, byId), {correct: 0, answered: 0, points: 0, total: 2});
  session.responses[question.id] = [second, first];
  assert.deepEqual(scoreSession(session, byId), {correct: 1, answered: 1, points: 2, total: 2});
});
