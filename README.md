# Réviz. · ISTQB® CT-AI v2

Application Android en français pour réviser la certification ISTQB® Test d’IA.

- **Fiches** — synthèses des sept chapitres avec recherche par mot-clé et suivi de lecture.
- **Quiz** — 51 questions originales, tous chapitres ou par thème, avec correction immédiate et renvoi au syllabus.
- **Examen blanc** — 40 questions, 44 points, seuil de 29 points et chronomètre de 60 ou 75 minutes. Le corrigé s’affiche à la remise.
- **Progression** — reprise de session, historique des scores et nouvelle série ciblée sur les erreurs.

## Installer ou compiler

L’APK de test se trouve dans les [versions GitHub](https://github.com/Virlez/Reviz-ISTQB-IA/releases). L’application cible Android 15 et nécessite Android 8.0 ou une version ultérieure avec Android System WebView à jour.

Pour compiler, ouvrir le dépôt dans Android Studio ou utiliser le SDK Android 35 et un JDK 17.

```sh
./gradlew :app:assembleDebug
```

Gradle produit le fichier `app/build/outputs/apk/debug/app-debug.apk`.

Pour vérifier la banque de questions et le barème avec Node.js 20 ou ultérieur.

```sh
node --test tests/engine.test.mjs
```

## Contenu et stockage

L’APK contient l’interface, ses ressources et les données initiales. Android initialise la base SQLite `reviz.db` au premier lancement. Cette base stocke les fiches, les questions, les sessions et la progression. La révision fonctionne hors connexion.

Les fiches synthétisent le syllabus français **ISTQB® CT-AI v2.0**. La structure des questions s’inspire de l’**exemple d’examen jeu A v2.2**. L’ISTQB® publie les documents de référence et la structure de l’examen sur la [page de la certification CT-AI](https://istqb.org/certifications/certified-tester-ai-testing-ct-ai/). Réviz. est un support indépendant.
