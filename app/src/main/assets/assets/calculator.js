export function evaluateCalculation(expression) {
  const input = expression.replace(/,/g, '.')
    .replace(/×/g, '*').replace(/÷/g, '/').replace(/−/g, '-');
  const parts = input.match(/\s+|(?:\d+(?:\.\d*)?|\.\d+)(?:e[+-]?\d+)?|[()+*/%\-]/gi) || [];
  const invalid = () => new Error('Vérifie les nombres, les opérations et les parenthèses.');
  if (parts.join('') !== input) throw invalid();
  const tokens = parts.filter(part => !/^\s/.test(part));

  let position = 0;

  function factor() {
    const token = tokens[position++];
    if (token === '+') return factor();
    if (token === '-') return -factor();

    let value;
    if (token === '(') {
      value = sum();
      if (tokens[position++] !== ')') throw invalid();
    } else if (token !== undefined && !Number.isNaN(Number(token))) {
      value = Number(token);
    } else {
      throw invalid();
    }
    if (tokens[position] === '%') {
      position++;
      value /= 100;
    }
    return value;
  }

  function product() {
    let value = factor();
    while (tokens[position] === '*' || tokens[position] === '/') {
      const operator = tokens[position++];
      const operand = factor();
      if (operator === '/' && operand === 0) throw new Error('Division par zéro.');
      value = operator === '*' ? value * operand : value / operand;
    }
    return value;
  }

  function sum() {
    let value = product();
    while (tokens[position] === '+' || tokens[position] === '-') {
      const operator = tokens[position++];
      const operand = product();
      value = operator === '+' ? value + operand : value - operand;
    }
    return value;
  }

  const result = sum();
  if (position !== tokens.length) throw invalid();
  if (!Number.isFinite(result)) throw new Error('Résultat hors limites.');
  return result;
}

function readable(expression) {
  return expression.replace(/\./g, ',').replace(/\*/g, '×').replace(/\//g, '÷').replace(/-/g, '−');
}

function replaceMisplacedPercent(expression) {
  return expression.replace(/%(?=[0-9.(])/g, '/');
}

export function mountCalculator(dialog) {
  const previous = dialog.querySelector('#calculator-previous');
  const display = dialog.querySelector('#calculator-display');
  const feedback = dialog.querySelector('#calculator-feedback');
  const divisionFix = dialog.querySelector('[data-calc="use-division"]');
  const announcement = dialog.querySelector('#calculator-announcement');
  const timer = dialog.querySelector('#calculator-timer');
  let expression = '';
  let evaluated = false;

  function reset() {
    expression = '';
    evaluated = false;
    previous.textContent = '';
    display.textContent = '0';
    feedback.hidden = true;
    divisionFix.hidden = true;
    announcement.textContent = '';
  }

  function close() {
    if (!dialog.open) return false;
    dialog.close();
    return true;
  }

  function enter(key) {
    feedback.hidden = true;
    divisionFix.hidden = true;
    announcement.textContent = '';
    if (key === 'clear') {
      reset();
      return;
    }
    if (key === 'use-division') {
      expression = replaceMisplacedPercent(expression);
      key = '=';
      display.focus();
    }
    if (key === '=') {
      if (!expression || evaluated) return;
      try {
        const result = evaluateCalculation(expression);
        previous.textContent = readable(expression) + ' =';
        expression = String(Number(result.toPrecision(15)));
        evaluated = true;
        announcement.textContent = 'Résultat ' + readable(expression);
      } catch (error) {
        const misplacedPercent = replaceMisplacedPercent(expression) !== expression;
        feedback.textContent = misplacedPercent ? 'Entre deux nombres, utilise ÷ pour diviser.' : error.message;
        feedback.hidden = false;
        divisionFix.hidden = !misplacedPercent;
      }
    } else {
      if (evaluated) previous.textContent = '';
      if (key === 'delete') expression = expression.slice(0, -1);
      else {
        if (evaluated && /^[0-9.(]$/.test(key)) expression = '';
        if (expression.length < 120) expression += key;
      }
      evaluated = false;
    }
    display.textContent = readable(expression) || '0';
  }

  dialog.addEventListener('click', event => {
    const button = event.target.closest('button[data-calc]');
    if (!button) return;
    if (button.dataset.calc === 'close') close();
    else enter(button.dataset.calc);
  });

  dialog.addEventListener('keydown', event => {
    if (event.ctrlKey || event.metaKey || event.altKey) return;
    const { key } = event;
    let action;
    if (key === 'Backspace') action = 'delete';
    else if (key === 'Delete') action = 'clear';
    else if (key === ',' || key === 'Decimal') action = '.';
    else if (key === 'Enter' && event.target === display) action = '=';
    else if (/^[0-9()+*/%\-.=]$/.test(key)) action = key;
    if (!action) return;
    event.preventDefault();
    enter(action);
  });

  return {
    open(timed) {
      timer.hidden = !timed;
      dialog.showModal();
    },
    close,
    reset,
  };
}
