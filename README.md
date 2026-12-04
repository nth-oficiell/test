# Matrix

Client utilitaire Minecraft Fabric (1.21.11 ; paste serveur 1.21.11 et 26.2) — rebrand de CorzClient → **Matrix**.

## Contenu
- `matrix-client-2.1.2.jar` — le mod compilé, prêt à mettre dans `.minecraft/mods`
- ⚠️ Supprime l'ancien `vortex-client-2.0.1.jar` de `.minecraft/mods` (l'addon donutlarp original n'est pas requis, tout est intégré)
- `Matrix/` — sources complètes (Gradle / Fabric Loom)

## Changements
- Modules shader supprimés : `HandShader`, `MotionBlur` (+ mixin `MixinGameRendererMotionBlur`, util `MotionBlurTexture`) — plus de crash de shader
- Tout rebrand « Corz » → « Vortex » (nom affiché, mod id `vortexclient`, packages `com.vortex.client`, assets `assets/vortexclient`)
- **Config conservée** : les modules restent sauvegardés dans `.minecraft/config/corzclient` avec les mêmes noms de modules/réglages, ta config existante se recharge telle quelle
- Licence et appareil : constants d'authentification conservés (aucune influence sur la config)

## Mise à jour : modules sus chunk remplacés (donutlarp)
- Ancienne logique « seed feature » des modules Sus retirée
- `Sus Chunk Finder` → marque la zone sus approximative autour de chaque base (données serveur `donutlarp:bases`, fuzz par hash)
- `SusChunkFinderV2` → marque le chunk doré au-dessus de chaque base
- Nouveau module `Activity Inspector` → chunks rouges d'activité sous terre (données serveur `donutlarp:activity`), toast/chat/son
- Receptors payload Fabric enregistrés au démarrage du client ; données nettoyées à la déconnexion
- Noms de modules gardés identiques → ta config existante reste valide

## Fix réseau sus chunks
- Les payloads `donutlarp:bases` / `donutlarp:activity` sont maintenant décodés octet par octet (buffer entier) comme l'addon original — corrige le `DecoderException: Packet custom_payload was larger than I expected`
- Enregistrement des payloads résilient si l'addon donutlarp original est aussi installé
- **Renommage complet Vortex → Matrix** (id `matrixclient`, packages `com.matrix.client`, assets, GUI)

## Build
```
cd Matrix
./gradlew build
```
Le jar remappé est écrit dans `Matrix/build/libs/matrix-client-2.1.2.jar`.
Nécessite JDK 25 pour lancer Gradle (Loom 1.18) ; le bytecode est compilé avec `--release 21`, donc le mod tourne sur un client Minecraft en Java 21+.
Le jar produit se trouve dans `Matrix/build/libs/`.

## Module `Optimizer` (Misc)
Module de perf (gains de FPS), pas de triche — tout est branché sur des chemins chauds réels :
- **Entity Cull** (activé) / **Entity Distance** (64 blocs, 16–160) : les mobs, items au sol, armor stands et bateaux au-delà de la distance ne sont plus rendus (`MixinEntityRenderManagerOptimizer` sur `shouldRender`). Les joueurs restent toujours visibles.
- **Cull Players** (désactivé) : applique la même distance aux joueurs, pour ceux qui veulent le maximum de FPS en zone bondée.
- **Block Entity Cull** (activé) / **Block Entity Distance** (48 blocs, 8–96) : coffres, panneaux, bannières, têtes et lits lointains ne sont plus rendus (`MixinBlockEntityRenderManagerOptimizer`).
- **Particle Cap** (désactivé) / **Particles / Tick** : jette les particules au-delà du quota par tick (`MixinParticleManager`) pour lisser les explosions de particules.
- **Chunk Scan Budget** / **Scan Budget** (25–200 %) : multiplie le budget de temps par tick partagé par les scanners de chunks (`ChunkScanScheduler`). Baisser = moins de travail par tick, donc moins de pics.
- **Profiler** : mesure `onGameTick`, `dispatchRender3D` et `dispatchRender2D` dans `ModuleRegistry` (EMA + pic), nomme les **3 modules les plus coûteux** (`profileTopSummary`) et compte les entités cull, résumé envoyé en chat à la désactivation du module.
- **Activé par défaut** (`isEnabledByDefault`) : un nouveau profil profite du cull sans rien régler. Ta config sauvegardée garde la main : si `modules.json` contient une entrée `Optimizer`, c'est elle qui s'applique.
- **View Cull corrigé** : la direction de visée est calculée depuis `Camera.getRotation()` (forward caméra `(0, 0, -1)` tourné dans le monde) au lieu d'un plan de frustum — les entités devant toi ne disparaissent plus. Le vecteur est réutilisé, zéro allocation par entité.

Les scanners de chunks ne gardent plus qu'un nombre borné de chunks suivis (8192) au lieu de croître indéfiniment.

Le jar prêt à jouer est aussi versionné ici : `Matrix/matrix-client-2.1.2.jar` (c'est l'URL utilisée par `update.json`).

## Paste serveur (op) — MatrixDetector 2.5.0
- Le bouton **Paste Schematic** de l'Auto Builder n'est plus réservé au solo : il apparaît aussi en multi quand le plugin **MatrixDetector** répond que le joueur est op (`isOp()` / permission `matrixdetector.paste`).
- À l'ouverture du builder, le client demande son statut au serveur sur le canal `matrixclient:paste` (kind 0) ; le plugin répond autorisé/refusé. Sans ce plugin, le bouton reste caché (un schéma collé côté client ne serait que des ghost blocks).
- Le client envoie ensuite le schéma gzippé par morceaux de 30 000 octets : origine, dimension, palette de block states, positions absolues, puis le NBT des block entities (coffres, crafters). Le plugin écrit les blocs lui-même puis restaure les contenus (`data merge block`) : aucun matériau requis, aucun ghost block.
- Le plugin refuse un non-op, un schéma d'une autre dimension, plus de `paste.max-blocks` blocs, plus de `paste.max-bytes` octets compressés et une origine à plus de `paste.max-distance` blocs ; il écrit `paste.blocks-per-tick` blocs par tick (pas de freeze du serveur).
- Réglages `config.yml` du plugin : `paste.enabled`, `paste.require-op`, `paste.max-blocks` (1000000), `paste.max-bytes` (128 Mo), `paste.blocks-per-tick` (4096), `paste.max-distance` (96, 0 = pas de limite), `paste.block-entities` (true).
- **Schemas plus grands** : jusqu'à 1 000 000 de blocs et 128 Mo compressés (client et plugin).
- Le plugin 2.5.0 est compilé contre `spigot-api:26.2-R0.1-SNAPSHOT` et tourne sur Paper 1.21.11 et 26.2+ (testé : enable + `/9console` sur 26.2, paste op + coffre/crafter sur 1.21.11).
- Contenus des coffres/crafters : le NBT complet de chaque block entity est envoyé (sans `id`/coordonnées) ; les items sans `Slot` reçoivent leur index de liste comme slot. Le plugin applique le tout avec `data merge block` sous le joueur op (`paste.block-entities: true`).
- Plugin prêt à déposer dans `plugins/` : `MatrixServerPlugin/MatrixDetector-2.5.0.jar`.

## Mise à jour : module SkinChanger (Visuals)
- Nouveau module `SkinChanger` dans Visuals : importe un PNG de skin depuis ton PC (bouton Import) ou dépose-le dans `.minecraft/config/corzclient/skins/` (bouton Reload)
- Application complète côté client : ton joueur (1ère/3ème personne), ta main, et les autres joueurs si « Apply To Others »
- Détection auto du modèle (Wide/Slim) ou forçage possible
- Le fichier importé est conservé dans la config (`Skin File`) → rechargé automatiquement à l'activation

## Schemas : plus grands, remplissage d'air, chargement (2.1.0 / 2.5.0)
- **Schemas plus grands** : 1 000 000 de blocs et 128 Mo compressés côté client comme côté plugin (`paste.max-blocks` / `paste.max-bytes`). Le cache de paste/preview monte aussi à 1 000 000 de cellules.
- **Replace Air** (Auto Builder, activé) : le paste envoie aussi les cellules d'air du schema, donc la zone entière est remplacée — c'est ce qu'il faut pour coller dans le sol, une paroi ou un build existant. Désactive-le pour n'envoyer que les blocs (payload plus léger).
- **Dossier des schemas** : `<instance>/corzclient/schematics/`. Les fichiers déposés dans l'ancien `matrixclient/schematics/` sont déplacés automatiquement.
- **Chargement** : les `.schem` gzippés ou non compressés sont acceptés, `BlockEntities` et `TileEntities` sont lus, et un échec affiche maintenant la raison exacte en chat (`Failed to parse <fichier>: <raison>`). Un `.schematic` MCEdit (ids numériques) est refusé avec un message clair : ré-enregistre-le en `.schem` (WorldEdit 7+) ou `.litematic`.
- **Calendrier de l'avent** (Theme Customizer → bouton `Open`, en décembre) : 24 portes, une par jour, un cadeau derrière chacune ; l'état est sauvegardé par année dans `config/corzclient/advent.txt`.

## FPS : diagnostic intégré et cull par défaut (2.1.2)
- **L'Optimizer est actif sans configuration** : entités au-delà de 64 blocs, block entities au-delà de 48, cône de vue 60° — les joueurs restent toujours rendus (`Cull Players` désactivé).
- **Chaque frame est profilée par module** (`ModuleRegistry`, EMA sur 5 %) : quand les FPS restent sous 35 pendant 12 s, le client écrit une seule fois en chat les **3 modules les plus lourds** en ms, puis les moyennes `tick / render3D / render2D` et les compteurs de cull. Maximum 3 rapports par session, un par 90 s ; réglage `Profiler` de l'Optimizer pour couper.
- **Culling de vue réparé** : la direction de visée venait d'un plan de frustum, elle est maintenant calculée depuis la rotation de la caméra — plus d'entités visibles supprimées à tort.
- Coût du profilage : deux `System.nanoTime()` par module actif et par phase (~5 µs/frame), aucun objet alloué dans la boucle.

## Fix resource pack / C2 knives et Anchor Aura (2.1.1)
- **Erreur de chargement des resources C2** : deux JSON de display (`knives/operative/display/melee/baseball_bat.json` et `dagger.json`) contenaient des commentaires `//` qui rendaient le JSON invalide et faisaient échouer `Field Bat` / `Field Dagger`. Ils sont maintenant du JSON valide (sans perdre les sections du fichier d'origine), et `C2Model` retire en plus les commentaires `//` (ligne entière ou en fin de ligne) et le BOM UTF-8 avant de parser.
- **Kits de sons de couteau** (`config/corzclient/knife_packs/c2visuals-knives-*.zip`) : noms de fichiers acceptés sans tenir compte de la casse, entrées `.ogg` acceptées même dans un dossier racine du zip, ancien dossier `config/matrixclient/knife_packs` repris si le nouveau est vide, scan lancé au démarrage du client (plus seulement au premier couteau), et un résumé unique en chat si un zip est ignoré (`nom invalide`, `taille > 64 Mo`, `aucun son`, zip illisible) avec `C2PackAudio.getStatusText()` pour l'état. Les clés de sons sont comparées sans tenir compte de la casse.
- **Police** : `assets/matrixclient/font/default.json` pointe maintenant vers le fichier réellement livré (`matrixclient:font/font.ttf`).
- **Anchor Aura** :
  - l'aura agit maintenant dans les dimensions où l'ancre explose (attribut `RESPAWN_ANCHOR_WORKS_GAMEPLAY`), au lieu de s'arrêter dans le Nether ;
  - un anchor **chargé** est détoné en priorité avant de recharger/poser ailleurs (le score de dégâts ne mélange plus charge et détonation) ;
  - la pose passe par le même chemin `act` (slot ancre, aim, clic sur la face du support) au lieu d'un `tryPlace` séparé, avec vérification que la cellule est libre (aucune entité) ;
  - les auto-dégâts sont vérifiés aussi pour la pose, rayon de recherche horizontal/vertical borné par `Range`, et la recherche de cible utilise les distances au carré ;
  - la détonation choisit un slot dont l'item ne peut pas poser de bloc (`BlockItem` interdit, glowstone/ancre exclus), donc le clic détoné au lieu de poser un bloc sur l'ancre ;
  - la pose auto exige encore glowstone + ancre dans la hotbar ;
  - si aucun slot ne permet de détoner (tout est `BlockItem`), l'aura retombe sur le chargement/la pose au lieu de rester bloquée sur un ancre chargé.
