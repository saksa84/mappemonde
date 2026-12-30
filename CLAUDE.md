# CLAUDE.md — Mappemonde

Quiz Android personnel sur le monde, en français, hors ligne, sans publicité. Projet indépendant de France Geography Quiz, dont il reprend le moteur (partie, chrono, progression, cadrage). État et suite : `docs/plan.md`.

- **Jeu original** : ne copier ni nom, ni interface, ni textes, ni images, ni niveaux d'un quiz existant.
- Interface : palette, tuiles et écran de jeu de France Geography Quiz (`ui/QuizStyle.kt`), choisis par l'utilisateur. Parcours : thème → continent → partie. Icônes de menu bleu clair, dessinées pour ce projet ; celles des continents viennent de `tools/build_icons.py`. Les captures de `/references/` restent hors de Git.
- Paquet `io.github.saksa84.mappemonde` : `data`, `game`, `map` (sans Android, testables), `progress`, `sound`, `ui`.
- Données : ne jamais modifier `assets/geo` à la main ; corriger `tools/build_world.py` et le relancer. Niveaux dans `assets/game/levels.json`.
- Tout pays dessiné comme un point doit rester touchable depuis la vue de départ de son continent (`RealWorldTest`).
- Toute nouvelle source va dans `docs/data-sources.md`, avec sa licence.
- Lancer les tests et essayer sur l'émulateur avant de dire qu'une étape est finie. Ne pas committer ni pousser sans demande explicite.
