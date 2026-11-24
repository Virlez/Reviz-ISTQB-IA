function aiTypes() {
  return `<figure class="study-figure">
    <figcaption>Types d’IA</figcaption>
    <h4>Par capacité</h4>
    <ul class="ai-capabilities">
      <li><strong>IA étroite</strong><span>Tâches spécialisées</span></li>
      <li><strong>IA générale</strong><span>Polyvalence comparable à celle de l’humain</span></li>
      <li><strong>Super-IA</strong><span>Capacités supérieures à celles de l’humain, hypothétiques</span></li>
    </ul>
    <h4>Par famille de techniques</h4>
    <div class="ai-family">
      <strong>Intelligence artificielle</strong>
      <small>Comprend aussi des systèmes à base de règles</small>
      <div class="ai-family ai-family-ml">
        <strong>Machine learning</strong><small>Apprend à partir de données</small>
        <div class="ai-family ai-family-deep">
          <strong>Deep learning</strong><small>Utilise des réseaux neuronaux profonds</small>
        </div>
      </div>
    </div>
    <p class="graphic-note">L’IA générative crée du contenu. Elle s’appuie souvent sur le deep learning.</p>
  </figure>`;
}

function datasetRoles() {
  return `<figure class="study-figure">
    <figcaption>Quel jeu pour quelle décision ?</figcaption>
    <ol class="dataset-flow">
      <li class="flow-train"><strong>Entraînement</strong><span>Apprendre les paramètres</span></li>
      <li class="flow-validate"><strong>Validation</strong><span>Choisir les hyperparamètres et le seuil</span></li>
      <li class="flow-test"><strong>Test indépendant</strong><span>Mesurer la performance finale</span></li>
    </ol>
  </figure>`;
}

const confusion = {
  vp: {count: 18, label: 'Vrais positifs'},
  fp: {count: 12, label: 'Faux positifs'},
  fn: {count: 4, label: 'Faux négatifs'},
  vn: {count: 66, label: 'Vrais négatifs'},
};
const {vp, fp, fn, vn} = Object.fromEntries(Object.entries(confusion).map(([key, cell]) => [key, cell.count]));
const total = vp + fp + fn + vn;
const percent = new Intl.NumberFormat('fr-FR', {style: 'percent', maximumFractionDigits: 1});
const metrics = {
  exactitude: {name: 'Exactitude', numerator: ['vp', 'vn'], other: ['fp', 'fn'],
    formula: '(VP + VN) ÷ total', calculation: `(${vp} + ${vn}) ÷ ${total}`, result: (vp + vn) / total},
  precision: {name: 'Précision', numerator: ['vp'], other: ['fp'],
    formula: 'VP ÷ (VP + FP)', calculation: `${vp} ÷ (${vp} + ${fp})`, result: vp / (vp + fp)},
  rappel: {name: 'Rappel', numerator: ['vp'], other: ['fn'],
    formula: 'VP ÷ (VP + FN)', calculation: `${vp} ÷ (${vp} + ${fn})`, result: vp / (vp + fn)},
  f1: {name: 'Score F1', numerator: ['vp'], other: ['fp', 'fn'],
    formula: '2 × VP ÷ (2 × VP + FP + FN)', calculation: `2 × ${vp} ÷ (2 × ${vp} + ${fp} + ${fn})`,
    result: 2 * vp / (2 * vp + fp + fn)},
};

function cellRole(metric, cell) {
  if (metric.numerator.includes(cell)) return 'numerator';
  if (metric.other.includes(cell)) return 'denominator';
  return 'unused';
}

function metricDetail(metric) {
  const tenths = metric.result * 1000;
  const sign = Math.abs(tenths - Math.round(tenths)) < 1e-9 ? '=' : '≈';
  return `<strong>${metric.formula}</strong><span>${metric.calculation} ${sign} <b>${percent.format(metric.result)}</b></span>`;
}

function matrixCell(key, metric) {
  const {label, count} = confusion[key];
  return `<td data-matrix-cell="${key}" data-matrix-role="${cellRole(metric, key)}"><strong>${count}</strong><abbr title="${label}">${key.toUpperCase()}</abbr></td>`;
}

function confusionMatrix() {
  const active = 'precision';
  return `<figure class="study-figure matrix-figure" data-confusion-matrix>
    <figcaption>Matrice de confusion</figcaption>
    <table class="confusion-table">
      <caption>Exemple sur ${total} dossiers. Les lignes indiquent la prédiction, les colonnes la réalité.</caption>
      <thead><tr><th scope="col">Prédiction / réalité</th><th scope="col">Réel positif</th><th scope="col">Réel négatif</th></tr></thead>
      <tbody>
        <tr><th scope="row">Prédit positif</th>${matrixCell('vp', metrics[active])}${matrixCell('fp', metrics[active])}</tr>
        <tr><th scope="row">Prédit négatif</th>${matrixCell('fn', metrics[active])}${matrixCell('vn', metrics[active])}</tr>
      </tbody>
    </table>
    <div class="matrix-legend"><span class="matrix-numerator">Numérateur</span><span class="matrix-denominator">Autres termes du dénominateur</span></div>
    <div class="metric-grid" role="group" aria-label="Choisir une métrique">
      ${Object.entries(metrics).map(([key, metric]) => `<button type="button" data-matrix-metric="${key}" aria-pressed="${key === active}">
        <span>${metric.name}</span><strong>${percent.format(metric.result)}</strong></button>`).join('')}
    </div>
    <div class="metric-detail" data-metric-detail aria-live="polite">${metricDetail(metrics[active])}</div>
  </figure>`;
}

export function selectConfusionMetric(figure, key) {
  const metric = metrics[key];
  for (const button of figure.querySelectorAll('[data-matrix-metric]')) {
    button.setAttribute('aria-pressed', String(button.dataset.matrixMetric === key));
  }
  for (const cell of figure.querySelectorAll('[data-matrix-cell]')) {
    cell.dataset.matrixRole = cellRole(metric, cell.dataset.matrixCell);
  }
  figure.querySelector('[data-metric-detail]').innerHTML = metricDetail(metric);
}

function deploymentModes() {
  return `<figure class="study-figure">
    <figcaption>Quel modèle répond au trafic réel ?</figcaption>
    <div class="deployment-panes">
      <div class="deployment-panel">
        <h4>Mode fantôme</h4>
        <div class="traffic-bar" aria-hidden="true"></div>
        <div class="traffic-legend"><span class="traffic-current">Modèle actif · 100 %</span></div>
        <p class="graphic-note">Le candidat calcule en parallèle. Ses réponses ne sont pas servies.</p>
      </div>
      <div class="deployment-panel">
        <h4>Déploiement canari</h4>
        <div class="traffic-bar traffic-bar-canary" aria-hidden="true"></div>
        <div class="traffic-legend"><span class="traffic-current">Modèle actif · 95 %</span><span class="traffic-candidate">Candidat · 5 %</span></div>
        <p class="graphic-note">Le candidat répond à une petite part du trafic, 5 % dans cet exemple.</p>
      </div>
    </div>
  </figure>`;
}

export function studyVisual(name) {
  switch (name) {
    case 'ai-types': return aiTypes();
    case 'dataset-roles': return datasetRoles();
    case 'confusion-matrix': return confusionMatrix();
    case 'deployment-modes': return deploymentModes();
    default: return '';
  }
}
