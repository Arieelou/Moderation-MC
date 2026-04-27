# HyzariaMod

HyzariaMod est une suite de modération et de staff premium pensée pour Paper 1.21.x, avec un focus sur le confort staff, les outils en jeu rapides et une présentation moderne en français.

## Fonctionnalités implémentées

- Mode staff sécurisé avec sauvegarde et restauration complète de l'état du joueur
- Outils staff via hotbar avec identifiants internes `PersistentDataContainer`
- Vanish avec visibilité staff, collision/pickup configurables et restauration correcte
- Freeze complet avec blocage des actions, commandes limitées et alertes de déconnexion
- Système CPS avec suivi clic gauche/droit, vue GUI et monitoring live
- Dashboard staff, profil joueur, historique, téléportation et confirmations GUI
- Sanctions complètes: ban, tempban, unban, mute, tempmute, unmute, warn, kick
- Historique des sanctions et consultation des avertissements
- Staff chat avec mode toggle
- SQLite par défaut avec support MySQL
- Logs et caches des sanctions actives

## Commandes

- `/staffmode`, `/smod`, `/mod`
- `/staff`, `/dashboard`, `/staffdashboard`
- `/vanish`, `/v`
- `/freeze <joueur> [raison]`
- `/unfreeze <joueur>`
- `/cps <joueur>`
- `/staffchat <message>` ou `/staffchat toggle`
- `/history <joueur>`
- `/warnings <joueur>`
- `/ban <joueur> [raison]`
- `/tempban <joueur> <durée> [raison]`
- `/unban <joueur>`
- `/mute <joueur> [raison]`
- `/tempmute <joueur> <durée> [raison]`
- `/unmute <joueur>`
- `/warn <joueur> [raison]`
- `/kick <joueur> [raison]`
- `/invsee <joueur>`
- `/endersee <joueur>`
- `/hyzariamod help|version|reload`

## Permissions

- `hyzariamod.admin`
- `hyzariamod.staff`
- `hyzariamod.staffmode`
- `hyzariamod.dashboard`
- `hyzariamod.vanish`
- `hyzariamod.vanish.see`
- `hyzariamod.freeze`
- `hyzariamod.unfreeze`
- `hyzariamod.cps`
- `hyzariamod.alerts`
- `hyzariamod.alerts.cps`
- `hyzariamod.alerts.spam`
- `hyzariamod.alerts.command`
- `hyzariamod.feed`
- `hyzariamod.staffchat`
- `hyzariamod.invsee`
- `hyzariamod.endersee`
- `hyzariamod.history`
- `hyzariamod.warnings`
- `hyzariamod.ban`
- `hyzariamod.tempban`
- `hyzariamod.unban`
- `hyzariamod.mute`
- `hyzariamod.tempmute`
- `hyzariamod.unmute`
- `hyzariamod.warn`
- `hyzariamod.kick`
- `hyzariamod.reload`

## Installation

1. Compile le plugin avec Maven.
2. Place le `.jar` dans le dossier `plugins/` du serveur.
3. Démarre le serveur une première fois pour générer les fichiers.
4. Ajuste `config.yml`, `messages.yml`, `staffmode.yml` et `alerts.yml`.
5. Configure la base MySQL si nécessaire, sinon SQLite sera utilisé automatiquement.

## Build

```bash
mvn clean package
```

Le jar final attendu est:

```bash
target/HyzariaMod-1.0.0.jar
```

## Fichiers de configuration

- `config.yml`: options globales, modules, base de données, vanish, freeze, dashboard
- `messages.yml`: tous les messages joueur et staff en français
- `staffmode.yml`: configuration de chaque outil staff
- `alerts.yml`: seuils, cooldowns et alertes

## Base de données

Tables créées automatiquement:

- `players`
- `sanctions`
- `logs`

Les sanctions actives sont chargées en cache au démarrage et les sanctions expirées sont nettoyées automatiquement.

## Premier setup conseillé

1. Vérifier les permissions LuckPerms.
2. Personnaliser les messages et les outils staff.
3. Tester `staffmode`, `vanish`, `freeze`, `cps`, `staffchat`.
4. Tester les sanctions sur un compte secondaire.
5. Vérifier la base de données générée.
