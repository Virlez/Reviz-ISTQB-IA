# Réviz. · ISTQB® CT-AI et CT-GenAI

Application Android native en Kotlin et Jetpack Compose pour réviser deux certifications ISTQB® en français : **Test d’IA (CT-AI v2.0)** et **Tester avec l’IA générative (CT-GenAI v1.1)**. Choisis ta certification dans le sélecteur. Les fiches lues, sessions et résultats restent distincts.

## Fiches de révision détaillées

- 12 chapitres, 53 thèmes et 48 schémas répartis entre les deux parcours. Chaque thème se déplie à la demande : explications, points à retenir, exemple, piège fréquent et référence au syllabus.
- 73 questions de rappel actif avec réponses masquées au départ. La recherche locale inclut les explications, les légendes, le texte des schémas et les questions de rappel.
- Les schémas suivent une colonne sur petit écran et gardent leurs titres, étapes et légendes sous forme de texte lisible par les technologies d’assistance. Les outils interactifs historiques de CT-AI restent disponibles.
- Les onglets Accueil, Fiches, Quiz et Examen utilisent des pictogrammes vectoriels de 24 dp, sans réduire la zone tactile.

Le lien de chaque chapitre ouvre le [syllabus officiel CT-AI v2.0 en français](https://cftl.fr/wp-content/uploads/2026/06/ISTQB-_CT-AI_Syllabus_v2.0-FR.pdf) ou le [syllabus CT-GenAI v1.1 en français](https://cftl.fr/wp-content/uploads/2026/06/CT-GenAI-Syllabus-v1.1-FR.pdf) à la page correspondante.

## Parcours CT-AI v2.0

- **Fiches** — 14 fiches express avec sections du syllabus, exemples et pièges fréquents, en complément des sept synthèses de chapitre. La recherche couvre l’ensemble des fiches.
- **Quiz** — Écran Android natif en Jetpack Compose. Les 270 questions couvrent les 43 objectifs d’apprentissage examinables. Choisis un chapitre, une série ou un barème de 1, 2 ou 3 points. Un quiz mixte tire au moins une question de chaque barème disponible quand la longueur le permet. Le corrigé et le bilan affichent les points obtenus.
- **Examen blanc** — 40 questions, 44 points, seuil de 29 points et chronomètre de 60 ou 75 minutes. Le corrigé s’affiche à la remise.
- **Progression** — reprise de session, historique des scores et nouvelle série ciblée sur les erreurs.

Le bouton **Calculatrice** apparaît sur les questions qui demandent un calcul, en quiz comme en examen blanc. Les fiches express illustrent les types d’IA, le rôle des jeux de données et les déploiements fantôme et canari. Dans la matrice de confusion, chaque métrique met en évidence les cases utilisées et affiche son calcul.

## Parcours CT-GenAI v1.1

- 5 synthèses de chapitre, des fiches express recherchables et 80 questions originales corrigées, reliées aux 37 objectifs du syllabus.
- Quiz par chapitre ou barème et examen blanc chronométré : **40 questions, 46 points, seuil de 30**, 60 ou 75 minutes. Chaque examen tire 40 questions différentes dans la banque de 80, avec les quotas par objectif du syllabus.
- La révision fonctionne hors connexion. Les ressources officielles s’ouvrent dans le navigateur : [syllabus français v1.1 (CFTL)](https://cftl.fr/wp-content/uploads/2026/06/CT-GenAI-Syllabus-v1.1-FR.pdf), [sujet d’entraînement A v1.1 (EN)](https://istqb.org/?download_id=6309&sdm_process_download=1) et [corrigé officiel A v1.1 (EN)](https://istqb.org/?download_id=6301&sdm_process_download=1). Un deuxième sujet v1.1 est disponible auprès de l’ASTQB et AT*SQA : [questions (EN)](https://astqb.org/assets/documents/ASTQB-GenAI_Sample-Questions.pdf) et [corrigé (EN)](https://astqb.org/assets/documents/ASTQB-GenAI_Sample-Answers.pdf). Le barème suit les [tables de structure de l’ISTQB®](https://istqb.org/wp-content/uploads/2026/11/ISTQB_Exam-Structure-Tables_v1.21.pdf#page=30).
- Les PDF officiels restent chez leurs éditeurs : les synthèses et les exercices intégrés sont propres à Réviz.

## Installer ou compiler

L’APK de test se trouve dans les [versions GitHub](https://github.com/Virlez/Reviz-ISTQB-IA/releases). L’application cible Android 15 et nécessite Android 8.0 ou une version ultérieure.

Pour compiler, ouvrir le dépôt dans Android Studio ou utiliser le SDK Android 35 et un JDK 17.

```sh
./gradlew :app:assembleDebug
```

Gradle produit le fichier `app/build/outputs/apk/debug/app-debug.apk`.

Les commandes et les cas couverts sont décrits dans la [stratégie de vérification](tests/README.md).

## Contenu et stockage

L’APK contient l’interface, ses ressources et les données initiales. Android initialise la base SQLite `reviz.db` pour CT-AI et `reviz-ct-genai.db` à la première ouverture du parcours CT-GenAI. Chaque base stocke ses fiches, questions, sessions et progressions. Le parcours CT-AI conserve sa base et son schéma existants. La mise à jour de la banque CT-GenAI ajoute les nouvelles questions en conservant les identifiants, les sessions en cours et l’historique. La révision fonctionne hors connexion. La mise à jour depuis les versions 1.0.0 à 1.4.1 importe les nouveaux contenus en conservant la progression et les sessions en cours.

Réviz. 1.6.0 relit les quiz et examens commencés dans les versions précédentes. Les dates d’échéance, les réponses enregistrées, les fiches lues et l’historique restent dans la base SQLite existante.

Les fiches synthétisent le syllabus français **ISTQB® CT-AI v2.0**. Réviz. est un support indépendant. L’ISTQB® publie le syllabus et le barème sur la [page de la certification CT-AI](https://istqb.org/certifications/certified-tester-ai-testing-ct-ai/).

- 46 exercices originaux suivent les objectifs du jeu A v2.2 et de son annexe. GASQ et l’ISTQB® publient le même sujet et le même corrigé en anglais. [Jeu A de l’ISTQB®](https://istqb.org/certifications/certified-tester-ai-testing-ct-ai/) · [Documents GASQ](https://www.gasq.org/en/exam-modules/istqb/istqb-certified-tester-ai-testing#downloads)
- 40 exercices originaux suivent les objectifs du sujet d’entraînement américain. [Jeu ASTQB et AT*SQA](https://astqb.org/istqb-ai-testing-sample-exam/)
- 2 exercices originaux s’appuient sur la comparaison entre la simulation GASQ en anglais et le jeu A v2.2. Ils portent sur les formes d’apprentissage et le rôle d’une graine aléatoire dans le test d’un système probabiliste. [Simulations GASQ](https://www.gasq.org/en/certification/sample-exams)
- Chaque chapitre propose deux exercices d’entraînement supplémentaires, l’un à 2 points et l’autre à 3 points. Ces 14 exercices sont disponibles dans les quiz. Toutes les réponses attendues sont nécessaires pour obtenir les points d’une question.
