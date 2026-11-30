import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { shuffle, isCorrect, makeSession, practiceQuestions, drawPracticeQuestions, mockQuestions, scoreSession } from '../app/src/main/assets/assets/engine.js';

const assets = new URL('../app/src/main/assets/', import.meta.url);
const { chapters, exam, questions } = JSON.parse(readFileSync(new URL('study-content.json', assets), 'utf8'));
const byId = new Map(questions.map(question => [question.id, question]));

// Objectifs examinables du syllabus CT-AI v2.0, hors exercices pratiques.
const syllabusObjectives = [
  '1.1.1', '1.1.2', '1.1.3', '1.1.4', '1.1.5', '1.1.6', '1.1.7', '1.1.8',
  '2.1.1', '2.1.2', '2.2.1',
  '3.1.1', '3.1.2', '3.1.4', '3.2.1', '3.2.3', '3.3.1', '3.4.1', '3.4.3',
  '4.1.1', '4.1.2', '4.1.3', '4.2.1', '4.2.2', '4.3.1', '4.3.2',
  '5.1.1', '5.1.2', '5.1.3', '5.1.4', '5.1.5', '5.1.6',
  '6.1.1', '6.1.2', '6.1.3', '6.1.4', '6.1.5', '6.1.7', '6.1.8', '6.1.9', '6.1.10',
  '7.1.1', '7.1.2',
];
const applicationObjectives = new Set(['3.3.1', '4.2.2', '5.1.5', '6.1.5']);

test('chaque question est rattachée à une fiche et a un corrigé valide', () => {
  assert.equal(chapters.length, 7);
  assert.equal(byId.size, questions.length);
  assert.equal(new Set(questions.map(question => question.prompt)).size, questions.length);
  for (const question of questions) {
    assert.ok(chapters.some(chapter => chapter.id === question.chapter));
    assert.equal(question.objective.split('.')[0], String(question.chapter));
    assert.ok(question.explanation.trim());
    assert.ok([1, 2, 3].includes(question.correct.length));
    assert.equal(question.choices.length, question.correct.length + 3);
    assert.equal(new Set(question.choices).size, question.choices.length);
    assert.equal(new Set(question.correct).size, question.correct.length);
    assert.ok(question.correct.every(index => Number.isInteger(index) && index >= 0 && index < question.choices.length));
  }
});

test('la banque couvre tous les objectifs examinables avec leur niveau cognitif', () => {
  assert.deepEqual(new Set(questions.map(question => question.objective)), new Set(syllabusObjectives));
  for (const {id, objective, level, points, practiceOnly, correct} of questions) {
    const application = applicationObjectives.has(objective);
    assert.equal(level, application ? 'K3' : 'K2', `Niveau de la question ${id}`);
    if (practiceOnly) {
      assert.ok([2, 3].includes(points), `Barème du quiz ${id}`);
      assert.equal(points, correct.length, `Nombre de réponses attendues pour la question ${id}`);
    } else {
      assert.equal(points, application ? 2 : 1, `Barème de l’examen ${id}`);
    }
  }
});

test('le quiz filtre les nouvelles séries par source et par chapitre', () => {
  const mainQuestions = Array.from({length: 40}, (_, index) => String(index + 1));
  const additionalQuestions = Array.from({length: 6}, (_, index) => `A${index + 1}`);
  assert.deepEqual(practiceQuestions(questions), questions);
  for (const [set, references] of [['istqb-a', [...mainQuestions, ...additionalQuestions]], ['astqb-v2', mainQuestions]]) {
    const series = practiceQuestions(questions, 0, set);
    assert.deepEqual(series.map(question => question.inspiration.question), references);
    assert.deepEqual(new Set(series.map(question => question.chapter)), new Set(chapters.map(chapter => chapter.id)));
    assert.deepEqual(practiceQuestions(questions, 3, set), series.filter(question => question.chapter === 3));
  }
  const gasq = practiceQuestions(questions, 0, 'gasq-en');
  assert.deepEqual(gasq.map(question => [question.inspiration.question, question.objective]), [['10', '3.1.1'], ['19', '4.1.3']]);
  assert.deepEqual(practiceQuestions(questions, 4, 'gasq-en'), gasq.slice(1));
  assert.deepEqual(practiceQuestions(questions, 7, 'gasq-en'), []);
});

test('chaque quiz court peut mélanger les trois barèmes dans chaque chapitre', () => {
  for (const chapter of chapters) {
    const pool = practiceQuestions(questions, chapter.id);
    const selection = drawPracticeQuestions(pool, 5, () => 0.4);
    assert.equal(selection.length, 5);
    assert.equal(new Set(selection.map(question => question.id)).size, 5);
    assert.deepEqual(new Set(selection.map(question => question.points)), new Set([1, 2, 3]));
    for (const points of [2, 3]) {
      const targeted = practiceQuestions(questions, chapter.id, '', points);
      assert.ok(targeted.some(question => question.practiceOnly));
      assert.deepEqual(targeted, pool.filter(question => question.points === points));
    }
  }
  const gasq = practiceQuestions(questions, 0, 'gasq-en');
  assert.equal(drawPracticeQuestions(gasq, 5).length, 2);
  assert.deepEqual(practiceQuestions(questions, 0, 'gasq-en', 3), []);
});

test('les exercices de métriques et les calculs ciblés proposent la calculatrice', () => {
  for (const question of questions.filter(item => item.objective === '3.3.1')) {
    assert.equal(question.calculator, true, `Question ${question.id}`);
  }
  for (const id of [142, 153, 154, 156]) assert.equal(byId.get(id).calculator, true);
  assert.ok(!byId.get(1).calculator);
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
    assert.ok(selection.every(question => !question.practiceOnly));
    assert.equal(new Set(selection.map(question => question.id)).size, 40);
    assert.equal(selection.reduce((total, question) => total + question.points, 0), 44);
    for (const [index, [k2, k3]] of exam.distribution.entries()) {
      assert.equal(selection.filter(question => question.chapter === index + 1 && question.level === 'K2').length, k2);
      assert.equal(selection.filter(question => question.chapter === index + 1 && question.level === 'K3').length, k3);
    }
  }
});

test('le tirage mélange une copie et privilégie les objectifs distincts avant de compléter', t => {
  const original = ['a', 'b', 'c', 'd'];
  assert.deepEqual(shuffle(original, () => 0.6), ['a', 'd', 'b', 'c']);
  assert.deepEqual(original, ['a', 'b', 'c', 'd']);

  t.mock.method(Math, 'random', () => 0.99);
  const pool = ['1.1.1', '1.1.1', '1.1.2'].map((objective, index) =>
    ({id: index + 1, chapter: 1, level: 'K2', objective}));
  assert.deepEqual(mockQuestions(pool, [[2, 0]]).map(({id}) => id), [1, 3]);
  assert.deepEqual(mockQuestions(pool, [[3, 0]]).map(({id}) => id), [1, 3, 2]);
});

test('une question à trois points exige toutes les réponses attendues', () => {
  const question = questions.find(item => item.points === 3);
  const [first, second, third] = question.correct;
  const wrong = question.choices.findIndex((_, index) => !question.correct.includes(index));
  const session = makeSession([question], null, 10_000);
  assert.deepEqual([...session.entries[0].order].sort(), [0, 1, 2, 3, 4, 5]);
  assert.equal(session.finished, false);
  assert.equal(session.deadline, null);
  assert.deepEqual(scoreSession(session, byId), {correct: 0, answered: 0, points: 0, total: 3});
  assert.equal(isCorrect(question, [first, second, third, wrong]), false);
  session.responses[question.id] = [first, second];
  assert.deepEqual(scoreSession(session, byId), {correct: 0, answered: 0, points: 0, total: 3});
  session.responses[question.id] = [first, second, wrong];
  assert.deepEqual(scoreSession(session, byId), {correct: 0, answered: 1, points: 0, total: 3});
  session.responses[question.id] = [third, first, second];
  assert.deepEqual(scoreSession(session, byId), {correct: 1, answered: 1, points: 3, total: 3});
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
