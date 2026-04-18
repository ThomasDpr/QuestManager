-- ─────────────────────────────────────────────────────────────────────────
--  QuestManager — Données initiales : templates de quêtes
--
--  À exécuter une fois après la création des tables :
--    docker exec -i questmanager-postgres psql -U quest_user -d questmanager < seed.sql
-- ─────────────────────────────────────────────────────────────────────────

-- Quêtes de minage
INSERT INTO quest_templates (name, description, quest_type, target_material, target_amount, xp_reward) VALUES
  ('Mineur de pierre',   'Casse 64 blocs de stone.',          'MINE_BLOCK', 'STONE',        64,  50),
  ('Chercheur de fer',   'Casse 32 blocs de minerai de fer.', 'MINE_BLOCK', 'IRON_ORE',     32,  80),
  ('Chercheur de charbon','Casse 32 blocs de charbon.',       'MINE_BLOCK', 'COAL_ORE',     32,  60),
  ('Diamant !',          'Trouve et casse 5 diamants.',       'MINE_BLOCK', 'DIAMOND_ORE',   5, 200),
  ('Creuseur de gravier','Casse 128 blocs de gravier.',       'MINE_BLOCK', 'GRAVEL',       128,  40);

-- Quêtes de bûcheron
INSERT INTO quest_templates (name, description, quest_type, target_material, target_amount, xp_reward) VALUES
  ('Bûcheron de chêne', 'Coupe 32 bûches de chêne.',       'CHOP_LOG', 'OAK_LOG',    32, 40),
  ('Bûcheron de sapin', 'Coupe 32 bûches de sapin.',       'CHOP_LOG', 'SPRUCE_LOG', 32, 40),
  ('Bûcheron de bouleau','Coupe 32 bûches de bouleau.',    'CHOP_LOG', 'BIRCH_LOG',  32, 40),
  ('Bûcheron de jungle', 'Coupe 16 bûches de jungle.',     'CHOP_LOG', 'JUNGLE_LOG', 16, 50);

-- Quêtes de pêche
INSERT INTO quest_templates (name, description, quest_type, target_material, target_amount, xp_reward) VALUES
  ('Pêcheur du dimanche', 'Pêche 10 poissons.',    'FISH', NULL, 10,  60),
  ('Pro de la canne',     'Pêche 30 poissons.',    'FISH', NULL, 30, 120);

-- Quêtes de combat
INSERT INTO quest_templates (name, description, quest_type, target_material, target_amount, xp_reward) VALUES
  ('Exterminateur de zombies', 'Tue 20 zombies.',    'KILL_MOB', 'ZOMBIE',   20,  80),
  ('Chasseur de squelettes',   'Tue 20 squelettes.', 'KILL_MOB', 'SKELETON', 20,  80),
  ('Tueur de creepers',        'Tue 10 creepers.',   'KILL_MOB', 'CREEPER',  10, 100),
  ('Chasseur de spiders',      'Tue 15 araignées.',  'KILL_MOB', 'SPIDER',   15,  70);

-- Quêtes de craft
INSERT INTO quest_templates (name, description, quest_type, target_material, target_amount, xp_reward) VALUES
  ('Crafteur de pain',    'Craft 16 pains.',          'CRAFT_ITEM', 'BREAD',           16,  50),
  ('Forgeron débutant',   'Craft 8 épées en fer.',    'CRAFT_ITEM', 'IRON_SWORD',       8, 100),
  ('Architecte',          'Craft 64 planches.',       'CRAFT_ITEM', 'OAK_PLANKS',      64,  30),
  ('Artisan de flèches',  'Craft 64 flèches.',        'CRAFT_ITEM', 'ARROW',           64,  60);

-- Quêtes de farming
INSERT INTO quest_templates (name, description, quest_type, target_material, target_amount, xp_reward) VALUES
  ('Agriculteur de blé', 'Récolte 32 blés mûrs.',        'HARVEST_CROP', 'WHEAT',     32,  50),
  ('Cultivateur de carottes', 'Récolte 32 carottes.',    'HARVEST_CROP', 'CARROTS',   32,  50),
  ('Éleveur de pommes de terre', 'Récolte 32 patates.',  'HARVEST_CROP', 'POTATOES',  32,  50);

-- Quêtes de commerce
INSERT INTO quest_templates (name, description, quest_type, target_material, target_amount, xp_reward) VALUES
  ('Commerçant débutant', 'Effectue 5 échanges avec un villageois.',  'TRADE_VILLAGER', 'VILLAGER',  5, 100),
  ('Marchand confirmé',   'Effectue 15 échanges avec un villageois.', 'TRADE_VILLAGER', 'VILLAGER', 15, 200);