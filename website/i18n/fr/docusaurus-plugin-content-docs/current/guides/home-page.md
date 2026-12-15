---
title: Page d'accueil
---

# Page d'accueil

Le catalogue s'ouvre sur une page d'accueil qui donne une vue d'ensemble de tous les composants de la bibliothèque. Vous
pouvez y revenir à tout moment avec l'entrée **Home** en haut de la sidebar, ou en cliquant sur le logo.

![Home](../assets/home.png)

## Contenu de la page d'accueil

1. Le contenu d'un fichier `CSTORIES.md` optionnel, rendu en Markdown (voir plus bas).
2. La liste des composants, organisée en sections qui suivent l'arbre de la sidebar. Chaque groupe de stories (le
   niveau juste au-dessus des stories, par exemple `Buttons`) devient une carte qui affiche :
    - le nom du groupe ;
    - un résumé, tiré du premier paragraphe de la documentation du composant référencé ;
    - le nombre de stories du groupe.

Un clic sur une carte ouvre la première story du groupe. Le champ de recherche de la sidebar filtre aussi la page
d'accueil.

:::tip
Écrivez un premier paragraphe court dans la KDoc de vos fonctions `@CStoryComponent` : c'est le résumé affiché sur la
page d'accueil. Voir [Documenter un composant](/guides/component-documentation).
:::

## Ajouter une introduction avec `CSTORIES.md`

Créez un fichier `CSTORIES.md` à la racine du module qui applique `dev.cstories.gradle` (à côté de son
`build.gradle.kts`) :

```text
lib/stories/
├── build.gradle.kts
├── CSTORIES.md
└── src/
```

Son contenu s'affiche en haut de la page d'accueil. Il supporte les titres, listes à puces et numérotées, tableaux,
gras, italique, code inline, blocs de code (avec un bouton de copie), liens (`[texte](https://…)` ou `<https://…>`) et
citations, y compris les alertes GitHub :

```markdown
> [!WARNING]
> `DemoButton(enabled = …)` est déprécié, utilisez `DemoButton(state = …)`.
```

Les cinq types d'alerte GitHub sont supportés : `[!NOTE]`, `[!TIP]`, `[!IMPORTANT]`, `[!WARNING]` et `[!CAUTION]`.
Chacun s'affiche avec son icône et sa couleur.

```markdown
# Design system CStories

Le design system CStories rassemble les composants Compose partagés par nos applications.

## Conventions

- Les composants sont sans état : remontez leur état dans l'appelant.
- Chaque composant accepte un paramètre `modifier`.
```

Le fichier est optionnel : sans lui, la page d'accueil n'affiche que la liste des composants. Son nom est fixe, et il
est lu à la construction du catalogue : une modification est prise en compte au build suivant, y compris en mode watch.

## Afficher la version de la bibliothèque

La sidebar affiche `<projet> - vX.Y.Z` sous le logo, où `<projet>` est le nom du projet Gradle racine. La version est la
propriété `version` lue dans le premier de ces fichiers qui déclare une valeur non vide (autre que `unspecified`) :

1. le `gradle.properties` du module qui applique `dev.cstories.gradle` ;
2. le `gradle.properties` à la racine du build.

```properties
version=1.4.0
```

Les autres fichiers (par exemple dans des répertoires intermédiaires) ne sont pas lus. Sans version, rien n'est affiché.

## Afficher les notes de version

Créez un fichier `CHANGELOG.md` à la racine du module qui applique `dev.cstories.gradle`, à côté de `CSTORIES.md`. Un
bouton **Release notes** apparaît alors à côté de la version de la bibliothèque dans la sidebar : un clic ouvre les
notes de version dans une fenêtre modale.

Chaque titre de niveau 1 (`# `) commence une version, de la plus récente à la plus ancienne. Utilisez des titres de
niveau 2 ou 3 à l'intérieur d'une version :

```markdown
# 1.4.0

### Added

- Composant `DemoChip`.

# 1.3.0

### Fixed

- `DemoButton` conserve sa largeur pendant le chargement.
```

La version dont le titre correspond à la version de la bibliothèque (en ignorant un préfixe `v` et les crochets de
Keep a Changelog, par exemple `# [1.4.0] - 2026-12-01`) est mise en avant avec un badge **Current**. Le texte placé
avant le premier titre est affiché en haut de la fenêtre. Les titres situés dans des blocs de code sont ignorés. Les notes de version supportent le même Markdown que
`CSTORIES.md`, y compris les liens et les alertes GitHub.

Le fichier est optionnel : sans lui, aucun bouton n'est affiché. Comme `CSTORIES.md`, son nom et son emplacement sont
fixes (un `CHANGELOG.md` à la racine du build n'est pas lu), et il est lu à la construction du catalogue.
