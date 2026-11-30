import { cpSync, existsSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { spawnSync } from 'node:child_process';

const root = fileURLToPath(new URL('../', import.meta.url));
const project = mkdtempSync(join(tmpdir(), 'reviz-android-mutants-'));
const namespace = 'io.github.virlez.reviz';
const sources = 'app/src/main';
const reports = 'app/build/test-results/testDebugUnitTest';
const gradleArgs = process.argv.slice(2);

const mutants = [
  {
    name: 'Sauter l’import du contenu à la mise à jour',
    source: 'StudyDatabase',
    pattern: /installStudyContent\(database\);?\s+return\b/g,
    replacement: 'return',
    test: 'StudyDatabaseTest.importsContentFromEveryOlderSchemaAndRetainsSessionsAndHistory',
  },
  {
    name: 'Supprimer la validation du JSON avant l’écriture',
    source: 'StudyDatabase',
    pattern: /^[ \t]*(?:new )?JSONObject\(snapshot\);?$/gm,
    replacement: match => match.replace('snapshot', '"{}"'),
    test: 'StudyDatabaseTest.replacesProgressAndRejectsAnInvalidSnapshotWithoutLosingTheLastOne',
  },
  {
    name: 'Désactiver les clés étrangères',
    source: 'StudyDatabase',
    pattern: /setForeignKeyConstraintsEnabled\(true\)/g,
    replacement: 'setForeignKeyConstraintsEnabled(false)',
    test: 'StudyDatabaseTest.freshInstallExposesBundledContentAndEnforcesRelations',
  },
  {
    name: 'Inclure les exercices hors barème dans l’examen',
    source: 'Quiz',
    pattern: /!it\.practiceOnly && it\.chapter/g,
    replacement: 'it.chapter',
    test: 'StudyLibraryTest.officialDrawKeepsQuestionCountWeightsAndChapterDistribution',
  },
  {
    name: 'Prolonger l’examen au-delà de l’échéance',
    source: 'Quiz',
    pattern: /now >= it/g,
    replacement: 'now > it',
    test: 'StudyLibraryTest.resumesAndExpiresALegacyExamOnceAtTheExactDeadline',
  },
  {
    name: 'Laisser l’expiration d’un ancien examen écraser une nouvelle tentative',
    source: 'QuizStore',
    pattern: /if \(candidate\.expired && sameExam == null\) return@editProgress/g,
    replacement: '',
    test: 'StudyLibraryTest.staleExamExpiryCannotReplaceANewAttempt',
  },
  {
    name: 'Ouvrir un lien de syllabus en HTTP',
    source: 'MainActivity',
    pattern: /uri\.scheme == "https" && /g,
    replacement: '',
    test: 'StudyVisualTest.officialLinkUsesAndroidIntentOnlyForHttps',
  },
  {
    name: 'Calculer chaque indicateur avec un dénominateur dix fois trop grand',
    source: 'StudyVisuals',
    pattern: /top\.toDouble\(\) \/ bottom/g,
    replacement: 'top.toDouble() / (10 * bottom)',
    test: 'StudyVisualTest.confusionFormulasUseTheExpectedCellsAndResults',
  },
  {
    name: 'Accepter une sélection incomplète dans le quiz natif',
    source: 'Quiz',
    pattern: / \|\| responses\[question\.id\]\?\.size != question\.correct\.size/g,
    replacement: '',
    test: 'QuizTest.checksOnlyCompleteSelectionsAndAwardsAllPointsOrZero',
  },
  {
    name: 'Accorder les points à une sélection complète mais erronée',
    source: 'Quiz',
    pattern: /if \(selected == question\.correct\) \{/g,
    replacement: 'if (selected.size == question.correct.size) {',
    test: 'QuizTest.checksOnlyCompleteSelectionsAndAwardsAllPointsOrZero',
  },
  {
    name: 'Perdre l’historique à la clôture du quiz natif',
    source: 'QuizStore',
    pattern: /session\.finished && previous\?\.optBoolean\("finished"\) != true/g,
    replacement: 'false',
    test: 'QuizStoreTest.resumesJavascriptSessionAndPreservesExamAndHistory',
  },
  {
    name: 'Remplacer la division de la calculatrice native par une multiplication',
    source: 'QuizCalculator',
    pattern: /else result \/ operand/g,
    replacement: 'else result * operand',
    test: 'QuizTest.supportsDecimalNotationDivisionAndPercentages',
  },
];

function runGradle(test) {
  rmSync(join(project, reports), {recursive: true, force: true});
  const selection = test ? ['--tests', namespace + '.' + test] : [];
  const result = spawnSync('./gradlew', [':app:testDebugUnitTest', ...selection, ...gradleArgs], {
    cwd: project, encoding: 'utf8', timeout: 5 * 60_000,
  });
  if (result.error) throw result.error;
  return result;
}

try {
  for (const path of ['gradle', 'gradlew', 'gradle.properties', 'settings.gradle.kts', 'app/build.gradle.kts', 'app/src']) {
    cpSync(join(root, path), join(project, path), {recursive: true});
  }
  const baseline = runGradle();
  if (baseline.status !== 0) throw Error('La référence Android doit réussir avant mutation.\n' + baseline.stdout + baseline.stderr);

  let killed = 0;
  for (const mutant of mutants) {
    const sourcePaths = [['java', 'java'], ['kotlin', 'kt']].map(([directory, ext]) =>
      join(project, sources, directory, 'io/github/virlez/reviz', mutant.source + '.' + ext)).filter(existsSync);
    if (sourcePaths.length !== 1) throw Error('Source Android introuvable ou ambiguë : ' + mutant.source);
    const [path] = sourcePaths;
    const original = readFileSync(path, 'utf8');
    if ([...original.matchAll(mutant.pattern)].length !== 1) throw Error('Point de mutation ambigu ou absent : ' + mutant.name);
    writeFileSync(path, original.replace(mutant.pattern, mutant.replacement));
    const result = runGradle(mutant.test);
    writeFileSync(path, original);
    const [suite, method] = mutant.test.split('.');
    const report = join(project, reports, 'TEST-' + namespace + '.' + suite + '.xml');
    const xml = existsSync(report) ? readFileSync(report, 'utf8') : '';
    const failed = xml.match(new RegExp('<testcase name="' + method + '"[^>]*>([\\s\\S]*?)</testcase>'))?.[1].includes('<failure ');
    if (result.status !== 0 && failed) {
      killed++;
      console.log('Détectée · ' + mutant.name);
    } else if (result.status === 0) {
      console.log('Non détectée · ' + mutant.name);
    } else {
      throw Error('Échec technique au lieu du test attendu pour « ' + mutant.name + ' ».\n' + result.stdout + result.stderr);
    }
  }
  console.log(killed + '/' + mutants.length + ' mutations Android ciblées détectées.');
  process.exitCode = killed === mutants.length ? 0 : 1;
} finally {
  rmSync(project, {recursive: true, force: true});
}
