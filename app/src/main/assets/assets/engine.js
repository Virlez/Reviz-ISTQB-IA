export function shuffle(items, random = Math.random) {
  const result = [...items];
  for (let index = result.length - 1; index > 0; index--) {
    const other = Math.floor(random() * (index + 1));
    [result[index], result[other]] = [result[other], result[index]];
  }
  return result;
}

export function practiceQuestions(questions, chapter, set, points) {
  return questions.filter(question => (!chapter || question.chapter === chapter) &&
    (!set || question.inspiration?.set === set) && (!points || question.points === points));
}

export function drawPracticeQuestions(pool, count, random = Math.random) {
  const firstByPoints = new Map();
  const extras = [];
  for (const question of shuffle(pool, random)) {
    if (firstByPoints.has(question.points)) extras.push(question);
    else firstByPoints.set(question.points, question);
  }
  return shuffle([...firstByPoints.values(), ...extras].slice(0, count), random);
}

export function mockQuestions(questions, distribution) {
  const examPool = questions.filter(question => !question.practiceOnly);
  const selected = distribution.flatMap(([k2, k3], index) => {
    const chapter = index + 1;
    return [['K2', k2], ['K3', k3]].flatMap(([level, count]) => {
      const pool = shuffle(examPool.filter(question => question.chapter === chapter && question.level === level));
      const firstByObjective = new Map();
      const extras = [];
      for (const question of pool) {
        if (firstByObjective.has(question.objective)) extras.push(question);
        else firstByObjective.set(question.objective, question);
      }
      return [...firstByObjective.values(), ...extras].slice(0, count);
    });
  });
  return shuffle(selected);
}

export function makeSession(questions, minutes = null, now = Date.now()) {
  return {
    entries: questions.map(question => ({
      id: question.id,
      order: shuffle(question.choices.map((_, index) => index)),
    })),
    position: 0,
    responses: {},
    checked: {},
    deadline: minutes === null ? null : now + minutes * 60_000,
    finished: false,
  };
}

export function isCorrect(question, selected) {
  return question.correct.length === selected.length &&
    question.correct.every(option => selected.includes(option));
}

export function scoreSession(session, questionsById) {
  let correct = 0;
  let answered = 0;
  let points = 0;
  let total = 0;
  for (const entry of session.entries) {
    const question = questionsById.get(entry.id);
    const selected = session.responses[entry.id] || [];
    total += question.points;
    if (selected.length === question.correct.length) answered++;
    if (isCorrect(question, selected)) {
      points += question.points;
      correct++;
    }
  }
  return {correct, answered, points, total};
}
