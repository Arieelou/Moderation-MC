# HyzariaMod

HyzariaMod est une suite de moderation premium pour Paper 1.21.10, pensee pour offrir une experience staff moderne, rapide et visuellement propre directement en jeu.

## Fonctionnalites

- Staff mode complet avec vanish, hotbar d'outils, vol et restauration d'inventaire
- Dashboard staff avec profils joueurs, actions rapides et navigation
- Monitoring CPS en direct avec stats et graphique textuel
- Feed staff temps reel pour joins, quits, chat et commandes
- Alertes configurables pour spam, CPS eleve, commandes sensibles et mouvements suspects
- Sanctions staff: ban, tempban, mute, tempmute, warn, kick, freeze
- Outils d'inspection: `invsee`, `endersee`, teleportation, suivi discret
- Persistance asynchrone SQLite avec support MySQL
- Messages 100% francais via MiniMessage

## Structure

- `service`: logique metier et infrastructure
- `command`: commandes moderation et dashboard
- `listener`: evenements Paper
- `model`: objets de domaine
- `util`: helpers de formatage et d'items

## Configuration

Le plugin fournit:

- `config.yml`
- `messages.yml`
- `staffmode.yml`
- `alerts.yml`

## Build

```bash
mvn clean package
```

Le jar final est genere dans `target/HyzariaMod-1.0.0.jar`.

## Runtime

- Plateforme: Paper 1.21.x
- Java recommande: 21
