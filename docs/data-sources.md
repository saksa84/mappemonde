# Sources des données

| Donnée | Source et version | Licence | Transformation |
|---|---|---|---|
| Contours des pays | Natural Earth 5.1.2, `ne_10m_admin_0_countries` | Domaine public | Mercator, Pacifique réuni, simplification sans trou entre voisins ; petits pays gardés détaillés (`tools/build_world.py`) |
| Capitales (nom français, position) | Natural Earth 5.1.2, `ne_10m_populated_places` | Domaine public | Corrections ci-dessous |
| Drapeaux | `hampusborgos/country-flags`, commit `c09927e` | Domaine public, selon le dépôt | SVG convertis en WebP de 480 px (`tools/build_flags.py`) |
| Sons | Synthétisés pour France Geography Quiz | MIT | Aucune |

## Choix

- **197 pays** : 193 membres de l'ONU, Vatican, Palestine, Taïwan, Kosovo.
- **Continents** : régions de l'ONU, telles que Natural Earth les donne (Russie en Europe ; Turquie, Chypre et Caucase en Asie ; Égypte en Afrique).
- **Frontières** : Natural Earth montre le contrôle de fait. Modifications : Crimée rattachée à l'Ukraine, Somaliland à la Somalie, Chypre du Nord à Chypre. Le Sahara occidental est un territoire de fond, non demandé.
- **Autres territoires** (Groenland, Porto Rico, Nouvelle-Calédonie…) : visibles, grisés, non touchables. La Guyane, la Réunion, etc. font partie de la France.

## Capitales corrigées à la main

- Guinée équatoriale : Ciudad de la Paz, décret du 2 janvier 2026 ([Le360 Afrique](https://afrique.le360.ma/politique/ciudad-de-la-paz-devient-la-nouvelle-capitale-de-la-guinee-equatoriale_N2FQNKPILFABJLWG3AR7S2K76A/)).
- Indonésie : Jakarta, tant que le décret de transfert n'est pas pris ([Jakarta Post, mai 2026](https://www.thejakartapost.com/indonesia/2026/05/15/court-ruling-raises-further-questions-over-nusantaras-future.html)).
- Natural Earth est dépassé ou incomplet pour le Burundi (Gitega), le Kazakhstan (Astana), Nauru (Yaren) et le Soudan du Sud (Djouba) : écrits à la main, sans source citée pour l'instant.
- Plusieurs capitales ou statut contesté : voir `NOTES` dans `tools/build_world.py` ; ces notes s'affichent après la réponse. Elles sont rédigées de mémoire et restent à sourcer.
- Corée du Nord : une presse de 2026 évoque un drapeau légèrement modifié, non vérifié. Celui du dépôt est conservé.
