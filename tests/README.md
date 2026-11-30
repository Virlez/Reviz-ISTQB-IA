# Vérification de Réviz.

| Risque | Niveau | Comportement attendu |
| --- | --- | --- |
| Calcul ou score erroné | Composant | Le moteur Kotlin applique les priorités, les décimales, la division et les pourcentages. Une sélection incomplète, exacte ou erronée produit le score attendu. |
| Tirage incompatible avec le CT-AI v2.0 | Composant et données | Le quiz mixte inclut les barèmes disponibles. L’examen tire 40 questions distinctes pour 44 points selon la répartition du syllabus. |
| Perdre une session, son échéance ou l’historique | Intégration SQLite | L’application importe le contenu sur installation neuve et depuis les schémas 1 à 6, relit les quiz et examens du format précédent et rend un examen expiré une seule fois. |
| Métrique erronée ou lien de syllabus incorrect | Composant et intégration système | La matrice sélectionne les cellules de chaque formule. Le lien HTTPS ouvre une intention Android de consultation. |
| Bloquer un parcours de révision | Système | L’APK ouvre un quiz Compose, calcule une division et restaure une sélection après relance. L’examen natif permet de sauter des questions et enregistre son score sur 44. La recherche de fiches, le calcul de la matrice et le marquage de lecture sont vérifiés à l’écran. |

Les partitions d’équivalence distinguent réponses exactes, incorrectes et incomplètes, ainsi que données de progression valides et invalides. Les tests de limites portent sur le délai exact de l’examen et les expressions invalides. Les tests de transition vérifient le démarrage, la reprise et la clôture des sessions.

## Exécution locale

Avec un JDK 17 et le SDK Android 35.

```sh
./gradlew :app:lintDebug :app:testDebugUnitTest
```

Sur un émulateur ou un appareil de test Android.

```sh
./gradlew :app:connectedDebugAndroidTest
```

Le scénario instrumenté utilise l’installation de test et réinitialise sa base locale avant chaque parcours.

## Tests de mutation ciblés

```sh
node tests/mutation-android.mjs
```

Le script Node.js lance les tests de référence puis injecte douze mutations Kotlin dans une copie temporaire du projet. Les mutations couvrent SQLite, le quiz, le barème et l’échéance de l’examen, le lien externe, la matrice et la calculatrice. Une mutation est détectée quand le test attendu échoue. Les erreurs de compilation ou d’environnement sont signalées séparément.
