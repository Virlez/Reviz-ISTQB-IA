# Réviz. · ISTQB® CT-AI v2

Application Android en français pour réviser la certification ISTQB® Test d’IA.

- **Fiches** — 14 fiches express avec sections du syllabus, exemples et pièges fréquents, en complément des sept synthèses de chapitre. La recherche couvre l’ensemble des fiches.
- **Quiz** — 256 questions originales couvrant les 43 objectifs d’apprentissage examinables, avec correction expliquée et renvoi au syllabus. Le filtre Série permet de cibler les exercices inspirés du jeu A de l’ISTQB®, du jeu ASTQB ou de la simulation GASQ.
- **Examen blanc** — 40 questions, 44 points, seuil de 29 points et chronomètre de 60 ou 75 minutes. Le corrigé s’affiche à la remise.
- **Progression** — reprise de session, historique des scores et nouvelle série ciblée sur les erreurs.

Le bouton **Calculatrice** apparaît sur les questions qui demandent un calcul, en quiz comme en examen blanc. Les fiches express illustrent les types d’IA, le rôle des jeux de données et les déploiements fantôme et canari. Dans la matrice de confusion, chaque métrique met en évidence les cases utilisées et affiche son calcul.

## Installer ou compiler

L’APK de test se trouve dans les [versions GitHub](https://github.com/Virlez/Reviz-ISTQB-IA/releases). L’application cible Android 15 et nécessite Android 8.0 ou une version ultérieure avec Android System WebView à jour.

Pour compiler, ouvrir le dépôt dans Android Studio ou utiliser le SDK Android 35 et un JDK 17.

```sh
./gradlew :app:assembleDebug
```

Gradle produit le fichier `app/build/outputs/apk/debug/app-debug.apk`.

Pour vérifier la banque de questions et le barème avec Node.js 20 ou ultérieur.

```sh
node --test tests/*.test.mjs
```

## Contenu et stockage

L’APK contient l’interface, ses ressources et les données initiales. Android initialise la base SQLite `reviz.db` au premier lancement. Cette base stocke les fiches, les questions, les sessions et la progression. La révision fonctionne hors connexion. La mise à jour depuis les versions 1.0.0 à 1.4.0 importe les nouveaux contenus en conservant la progression et les sessions en cours.

Les fiches synthétisent le syllabus français **ISTQB® CT-AI v2.0**. Réviz. est un support indépendant. L’ISTQB® publie le syllabus et le barème sur la [page de la certification CT-AI](https://istqb.org/certifications/certified-tester-ai-testing-ct-ai/).

- 46 exercices originaux suivent les objectifs du jeu A v2.2 et de son annexe. GASQ et l’ISTQB® publient le même sujet et le même corrigé en anglais. [Jeu A de l’ISTQB®](https://istqb.org/certifications/certified-tester-ai-testing-ct-ai/) · [Documents GASQ](https://www.gasq.org/en/exam-modules/istqb/istqb-certified-tester-ai-testing#downloads)
- 40 exercices originaux suivent les objectifs du sujet d’entraînement américain. [Jeu ASTQB et AT*SQA](https://astqb.org/istqb-ai-testing-sample-exam/)
- 2 exercices originaux s’appuient sur la comparaison entre la simulation GASQ en anglais et le jeu A v2.2. Ils portent sur les formes d’apprentissage et le rôle d’une graine aléatoire dans le test d’un système probabiliste. [Simulations GASQ](https://www.gasq.org/en/certification/sample-exams)
