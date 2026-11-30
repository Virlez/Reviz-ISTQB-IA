# Vérification de Réviz.

La stratégie privilégie les tests rapides et réserve deux parcours critiques à un appareil Android. Les cas couvrent le barème CT-AI v2.0, la reprise de révision hors connexion et le contrat entre l’activité, la WebView et SQLite.

| Risque | Niveau | Comportement attendu |
| --- | --- | --- |
| Calcul ou score erroné | Composant | Priorités de calcul, décimales, division et pourcentages en JavaScript et Kotlin. Une sélection incomplète, exacte ou erronée produit le score attendu. |
| Tirage incompatible avec le CT-AI v2.0 | Composant | Les quiz mixtes incluent les barèmes disponibles. L’examen tire 40 questions distinctes pour 44 points selon la répartition du syllabus. |
| Perte d’une session ou d’un historique | Intégration de composants | SQLite native importe le contenu sur une installation neuve et depuis les schémas 1 à 6. Un état invalide est refusé et la dernière sauvegarde est relue à la réouverture. Le quiz Compose reprend une session WebView et ajoute son score au même historique SQLite. |
| Écart entre le moteur et l’interface | Intégration de composants | Les scripts de l’application pilotent le DOM avec un pont simulé. Le quiz à trois points reprend une sélection partielle. L’examen expiré ferme la calculatrice et n’enregistre qu’un résultat. |
| Chargement distant ou contrat WebView rompu | Intégration système | L’activité sert les ressources locales, expose les trois méthodes du pont et remet uniquement les liens HTTPS de premier niveau au navigateur système. Le test intercepte l’intention Android. |
| Un candidat ne peut plus réviser ou rendre son examen | Système et scénarios d’acceptation automatisés | L’APK ouvre un quiz Compose depuis l’accueil, vérifie la division, reprend une sélection sauvegardée et affiche 3/3. La simulation WebView se rend sur 44 points et enregistre son résultat. |

Les partitions d’équivalence distinguent réponses exactes, incorrectes et incomplètes, ainsi que snapshots JSON valides et invalides. L’analyse des valeurs limites couvre notamment le passage de deux à trois réponses, la fin du temps imparti et les expressions invalides. Les tests de transition d’état vérifient le démarrage, la reprise et la clôture d’une session.

## Exécution locale

Avec Node.js 22 ou ultérieur, un JDK 17 et le SDK Android 35.

```sh
npm ci
npm test
./gradlew :app:lintDebug :app:testDebugUnitTest
npm run test:mutation
npm run test:mutation:android
```

Sur un émulateur ou appareil de test Android avec WebView à jour.

```sh
./gradlew :app:connectedDebugAndroidTest
```

Les scénarios instrumentés utilisent la base locale de l’installation de test et réinitialisent cette base au début de chaque parcours.

## Mutation

Stryker génère des mutations sur le moteur de quiz et l’évaluateur de calcul. Les rapports sont dans `reports/mutation/`. Un mutant survivant invite à vérifier le cas métier ou à déterminer si la mutation est équivalente. Le score de Stryker inclut les mutants arrêtés à la limite de temps.

Les mutations Android ciblent cinq régressions dans une copie temporaire. Le script lance d’abord les tests de référence et exige ensuite l’échec du test désigné pour chaque mutation. Une erreur de compilation ou d’environnement n’est pas comptée comme une détection. Le même jeu de mutations peut être exécuté sur les sources Java et Kotlin.
