# 🤝 Contribuer à FlashAlert / Contributing to FlashAlert

[🇫🇷 Français](#-français) | [🇺🇸 English](#-english)

---

## Français

Merci de votre intérêt pour **FlashAlert** ! Les contributions sous toutes leurs formes (rapports de bugs, suggestions d'améliorations, traductions, code) sont les bienvenues.

### Signaler un bug ou proposer une fonctionnalité
- Avant d'ouvrir un ticket, vérifiez dans la liste des [Issues GitLab](https://gitlab.com/jnda/FlashAlert/-/issues) si le sujet n'a pas déjà été abordé.
- Pour un bug, décrivez précisément :
  - Le modèle de votre appareil et la version d'Android.
  - Les étapes pas à pas pour reproduire le comportement.
  - Le comportement attendu vs le comportement observé.
  - Si possible, les logs applicatifs (activables dans les paramètres de FlashAlert).

### Contribuer au code

#### Prérequis et Environnement
- **JDK 17** ou supérieur.
- **Android Studio** (dernière version stable recommandée) ou Android SDK en ligne de commande.
- **Gradle Wrapper** inclus dans le dépôt.

#### Commandes utiles
```bash
# Compiler le projet en mode Debug
./gradlew assembleDebug

# Lancer la suite complète de tests unitaires
./gradlew test

# Vérifier la qualité du code (Lint)
./gradlew lint
```

#### Conventions de code et de commit
- Nous utilisons les conventions [Conventional Commits](https://www.conventionalcommits.org/fr/) :
  - `feat(...)`: Nouvelle fonctionnalité.
  - `fix(...)`: Correction d'un bug.
  - `refactor(...)`: Restructuration du code sans changement de comportement.
  - `docs(...)`: Documentation et changelogs.
  - `test(...)`: Ajout ou correction de tests.
  - `chore(...)`: Maintenance, mise à jour de dépendances, release.
- Référencez systématiquement le numéro d'issue GitLab dans vos messages de commit (ex: `fix(flash): arrêt clignotement infini (#102)`).

#### Soumettre une Merge Request (MR)
1. Forkez le dépôt et créez une branche descriptive (`feature/nom-de-la-feature` ou `fix/nom-du-bug`).
2. Assurez-vous que `./gradlew test` s'exécute sans aucune erreur.
3. Ouvrez une Merge Request vers la branche `master` en expliquant clairement vos modifications.

Consultez la liste de nos contributeurs dans [CONTRIBUTORS.md](CONTRIBUTORS.md).

---

## English

Thank you for your interest in **FlashAlert**! Contributions of any kind (bug reports, feature suggestions, translations, code) are warmly appreciated.

### Reporting Bugs & Feature Requests
- Check existing [GitLab Issues](https://gitlab.com/jnda/FlashAlert/-/issues) to see if the topic has already been discussed.
- For bug reports, please include:
  - Device model and Android version.
  - Step-by-step instructions to reproduce the issue.
  - Expected vs. actual behavior.
  - Relevant logs if available (toggleable from FlashAlert settings).

### Contributing Code

#### Prerequisites
- **JDK 17+**
- **Android Studio** (latest stable version recommended) or Android SDK command-line tools.
- **Gradle Wrapper** included in the repository.

#### Useful Commands
```bash
# Build Debug APK
./gradlew assembleDebug

# Run unit tests
./gradlew test

# Run Lint checks
./gradlew lint
```

#### Commit Message Guidelines
We follow [Conventional Commits](https://www.conventionalcommits.org/):
- `feat(...)`: New features.
- `fix(...)`: Bug fixes.
- `refactor(...)`: Code refactoring without behavior change.
- `docs(...)`: Documentation and changelogs.
- `test(...)`: Adding or updating tests.
- `chore(...)`: Maintenance, dependency updates, release preparation.
Always reference the GitLab issue ID when applicable (e.g., `fix(flash): stop infinite flashing (#102)`).

#### Submitting a Merge Request
1. Fork the repo and create a dedicated branch (`feature/feature-name` or `fix/bug-name`).
2. Verify that `./gradlew test` passes completely.
3. Open a Merge Request against `master` describing your changes.

Check out our full contributors list in [CONTRIBUTORS.md](CONTRIBUTORS.md).
