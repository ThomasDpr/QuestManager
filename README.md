# QuestManager

Plugin Minecraft Paper — quêtes journalières uniques par joueur.

## Table des matières

- [Présentation](#présentation)
- [Stack technique](#stack-technique)
- [Installation (dev)](#installation-dev)
- [Architecture du projet](#architecture-du-projet)
- [Base de données](#base-de-données)
- [Commandes](#commandes)
- [Build & déploiement](#build--déploiement)
- [Convention de commits](#convention-de-commits)

---

## Présentation

QuestManager génère chaque jour un set de quêtes aléatoires **différentes pour chaque joueur**. Les quêtes couvrent tous les types d'actions (minage, pêche, combat, craft, farming, commerce…) et récompensent en **XP**.

Règles importantes :
- Les quêtes ne sont actives **qu'en mode Survie**. Créatif, Spectateur et Aventure sont ignorés.
- Le tracking se fait **à l'event** (jamais en vérifiant l'inventaire).
- Un bloc ne compte que s'il **droppe bien** (bon outil utilisé).
- Les joueurs sont identifiés par leur **UUID** (pas le pseudo).

---

## Stack technique

| Composant | Version |
|---|---|
| Java | 25 (Amazon Corretto) |
| Paper API | 26.1.2.build.+ |
| Gradle | 8.14 |
| Shadow Plugin | 9.4.1 |
| HikariCP | 7.0.2 |
| PostgreSQL JDBC | 42.7.10 |
| SQLite JDBC | 3.53.0.0 |
| Docker postgres | 18 |

---

## Installation (dev)

### Prérequis

- Windows 11 + WSL2
- Docker Desktop
- Amazon Corretto 25 (`JAVA_HOME` configuré)
- VSCode Portable avec l'extension Gradle

### 1. Cloner le repo

```bash
# Dans WSL
cd /mnt/c/Dev
git clone git@github.com:ThomasDpr/QuestManager.git
cd QuestManager
git checkout develop
```

### 2. Démarrer PostgreSQL

```bash
# Depuis C:\Dev\ (ou /mnt/c/Dev/ dans WSL)
docker-compose up -d

# Vérifier que le conteneur est healthy
docker ps
```

### 3. Insérer les données initiales

```bash
docker exec -i questmanager-postgres psql -U quest_user -d questmanager < docs/seed.sql
```

### 4. Lancer le serveur Paper de test

```bash
# Compile et démarre Paper avec le plugin automatiquement
./gradlew runServer
```

### 5. Compiler uniquement (pour copier le jar)

```bash
./gradlew clean shadowJar
# → build/libs/QuestManager-1.0.0-SNAPSHOT.jar
```

---

## Architecture du projet

```
fr.thomas.questmanager/
├── QuestManager.java          # onEnable / onDisable, cache des quêtes actives
├── Quest.java                 # Modèle immuable d'un template de quête
├── QuestType.java             # Enum : MINE_BLOCK, KILL_MOB, CRAFT_ITEM...
├── QuestListener.java         # Events Minecraft → mise à jour progression
├── commands/
│   ├── QuestCommand.java      # /quest — affiche les quêtes du joueur
│   └── QuestAdminCommand.java # /questadmin — outils dev/admin
└── database/
    ├── DatabaseProvider.java  # Interface commune
    ├── ActiveQuest.java       # Quête + progression d'un joueur
    ├── PostgreSQLProvider.java# Implémentation PostgreSQL + HikariCP
    └── SQLiteProvider.java    # Implémentation SQLite (fallback)
```

---

## Base de données

### Tables

#### `quest_templates`

| Colonne | Type | Description |
|---|---|---|
| `id` | SERIAL | Clé primaire |
| `name` | VARCHAR(100) | Nom affiché |
| `description` | TEXT | Description |
| `quest_type` | VARCHAR(50) | Valeur de l'enum QuestType |
| `target_material` | VARCHAR(100) | Bloc/entité ciblé (nullable) |
| `target_amount` | INT | Nombre d'actions à accomplir |
| `xp_reward` | INT | XP donnée à la complétion |

#### `player_progress`

| Colonne | Type | Description |
|---|---|---|
| `player_uuid` | UUID | Identifiant du joueur |
| `quest_id` | INT | FK → quest_templates |
| `quest_date` | DATE | Date du jour (clé composite) |
| `current_progress` | INT | Progression courante |
| `completed` | BOOLEAN | Quête validée ? |
| `completed_at` | TIMESTAMPTZ | Heure de complétion |

### Sélection du provider

Dans `config.yml` :

```yaml
database:
  type: "postgresql"   # ou "sqlite"
```

---

## Commandes

### Joueur

| Commande | Description |
|---|---|
| `/quest` | Affiche les quêtes du jour et leur progression |

### Admin / Dev (`questmanager.admin`)

| Commande | Description |
|---|---|
| `/questadmin reload` | Recharge config.yml et les templates depuis la BDD |
| `/questadmin reset <joueur>` | Invalide le cache → nouvelles quêtes au prochain accès |
| `/questadmin shuffle <joueur>` | Nouveau tirage aléatoire immédiat |
| `/questadmin list` | Liste tous les templates disponibles |

---

## Build & déploiement

```bash
# Fat-jar prêt à déployer (drivers BDD inclus)
./gradlew clean shadowJar

# Serveur de test (télécharge Paper automatiquement)
./gradlew runServer
```

Le jar final se trouve dans `build/libs/QuestManager-1.0.0-SNAPSHOT.jar`.

---

## Convention de commits

Ce projet suit les **Conventional Commits** :

```
feat: ajout du tracking de la pêche
fix: correction du comptage des blocs sans drop
chore: mise à jour de HikariCP vers 7.0.2
docs: mise à jour du README
refactor: extraction de la logique de cache
```

Branches : `develop` (défaut), `feature/*`, `fix/*`