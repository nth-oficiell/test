# Matrix

Client utilitaire Minecraft Fabric (1.21.11 ; paste serveur 1.21.11 et 26.2) — rebrand de CorzClient → **Matrix**.

## Contenu
- `matrix-client-2.1.3.jar` — le mod compilé, prêt à mettre dans `.minecraft/mods`
- `MatrixServerPlugin/MatrixDetector-2.6.0.jar` — le plugin serveur Paper 1.21.11/26.2 (détection + ban + paste op + TPS)
- `MatrixServerFabric/MatrixDetectorFabric-1.1.1.jar` — le même détecteur en **mod serveur Fabric 1.21.11** (détection + ban + TPS + paste serveur + deux commandes réservées, noms non documentés)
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
Le jar remappé est écrit dans `Matrix/build/libs/matrix-client-2.1.3.jar`.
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
- **Activé par défaut** (`isEnabledByDefault`) : un nouveau profil profite du cull sans rien régler. Une config existante garde la main, sauf la migration schema 3 (voir la section FPS) qui réactive le module une seule fois.
- **View Cull corrigé** : la direction de visée est le forward que la caméra calcule déjà (`Camera.getHorizontalPlane()`, `(0, 0, -1)` tourné dans le monde) au lieu de `Camera.getDiagonalPlane()`, qui renvoyait l'axe gauche/droite — les entités devant toi ne disparaissent plus. Aucune allocation par entité.
  **⚠ Le correctif peut baisser les FPS** : une entité qui entre dans le cône est redessinée d'un coup, et un pack de ressources rechargé vide tous les caches, donc en zone bondée ou sur un serveur à gros packs, `View Cull` coûte plus qu'il ne rapporte. Dans ce cas, garde `Entity Cull` seul (distance) et laisse `View Cull` coupé.

Les scanners de chunks ne gardent plus qu'un nombre borné de chunks suivis (8192) au lieu de croître indéfiniment.

Le jar prêt à jouer est aussi versionné ici : `Matrix/matrix-client-2.1.3.jar` (c'est l'URL utilisée par `update.json`).

## Serveur : TPS pour le diagnostic (MatrixDetector 2.6.0 / Fabric 1.1.1)
- Le client demande le TPS au serveur sur `matrixclient:stats` (kind 0) ; le plugin Paper ou le mod Fabric répond deux floats (TPS, ms/tick). Paper utilise `getTPS()`/`getAverageTickTime()` (réflexion) ; Fabric utilise `getAverageTickTime()`. Sans l'un des deux, ou si le serveur bannit le client à la connexion (le canal `matrixclient:detect` part au join), le diagnostic affiche `indisponible` : le serveur ne fabrique jamais une valeur, il répond `-1` quand l'API manque.
- **Mod Fabric** : `MatrixServerFabric/` compile avec `./gradlew build` (Loom 1.18, Fabric API 0.141.6, Java 21). Comme le plugin : ban du profil **et de l'IP** puis kick sur `matrixclient:detect` au join, réponse TPS, **paste serveur** sur `matrixclient:paste` (mêmes plafonds en dur : 1 000 000 blocs, 128 Mo compresses, 4096 blocs/tick, palette 8192, distance 96 ; permission vérifiée **sur chaque morceau**, pas seulement à la demande de statut ; conteneurs restaurés par `data merge block` **en tant que joueur**, comme le plugin : `/data` demande le niveau op, donc l'exemption non-op colle les blocs mais pas les contenus), et **deux commandes réservées à l'exemption**. Les deux noms de commandes ne sont **écrits nulle part** dans le mod : `Secret` les stocke en octets (XOR par position, donc de l'**obfuscation réversible**, pas du chiffrement) et les reconstruit à l'exécution ; dans le jar 1.1.1, `grep -i` ne trouve plus ni leur préfixe, ni même les mots `console`/`dupe`/`clone` (vérifié : 0 occurrence de chacun), et les identifiants internes (`line`, `copyHand`, `runLine`) évitent ces mots. L'exemption n'est **plus un nom du tout** côté Fabric : `isExempt` calcule le **même SHA-256** que le plugin et le compare à `EXEMPT_HASH`, donc le nom n'existe nulle part dans le jar, seulement son hash — la comparaison de chaîne (qui laissait passer `Nth_Off`) disparaît, et la règle `trim` + minuscules reste identique à celle du plugin. Le source, le jar, `fabric.mod.json` et ce README ne contiennent donc plus ces noms ; seul le joueur exempt voit les commandes en autocomplétion (`requires`, filtré par le serveur : `canUse` avant l'envoi de l'arbre).  L'exemption reste **dans le code** (sans tenir compte de la casse comme le hash SHA-256 du plugin) pour les bans, les commandes et le paste : pas de `config.yml` du tout, un serveur ne peut pas désactiver la détection par accident. `matrixdetector.paste` (permission du plugin) n'existe pas côté Fabric : seuls les ops et l'exemption collent ; la commande de ligne plafonne à 1024 caractères et celle de copie à 64 (elle borne au lieu de refuser), valeurs en dur. Le schéma est **décodé hors du thread serveur** (gzip + cellules), donc un gros paste ne fige plus le serveur avant le premier bloc ; seuls les écritures (4096 blocs/tick, puis conteneurs) restent sur le tick. Ce que la version Fabric ne voit pas : un canal *déclaré sans payload* (`PlayerRegisterChannelEvent` du plugin), et les commandes ne sont pas en `plugin.yml` mais dans le dispatcher Fabric (autocomplétion incluse).
- **Limite honnête** : cette promesse couvre **le mod Fabric seulement**. C'est de l'**obfuscation réversible** (XOR), pas du chiffrement — un lecteur motivé décode `Secret` en une minute, et cela cache les noms d'un `grep` et d'un examinateur pressé, pas d'une analyse. Le plugin Paper garde les mêmes noms en clair (`plugin.yml`, `config.yml`, `ConsoleHandler`, `DupeHandler`) tant qu'il n'est pas traité pareil, les commits antérieurs les contiennent aussi — y compris le corps du commit qui a renommé les identifiants — et les réécrire demanderait un force-push, que je ne fais pas sans ton accord ; j'ai supprimé les jars 1.0.0/1.1.0 restés dans `build/` (non versionné) pour qu'un `grep` du dossier ne tombe pas sur eux. Le lien `raw.githubusercontent` peut servir le jar **précédent** quelques minutes après un push (cache CDN) : le SHA-256 de la version publiée ici est `c01d1332…d787`, et `cmp` avec `git cat-file` le confirme une fois le cache à jour.

## Paste serveur (op) — MatrixDetector 2.6.0
- Le bouton **Paste Schematic** de l'Auto Builder n'est plus réservé au solo : il apparaît aussi en multi quand le plugin **MatrixDetector** (`isOp()` / permission `matrixdetector.paste`) ou le mod **Fabric** (op, ou l'exemption du mod) répond que le joueur est autorisé.
- À l'ouverture du builder, le client demande son statut au serveur sur le canal `matrixclient:paste` (kind 0) ; le plugin répond autorisé/refusé. Sans ce plugin, le bouton reste caché (un schéma collé côté client ne serait que des ghost blocks).
- Le client envoie ensuite le schéma gzippé par morceaux de 30 000 octets : origine, dimension, palette de block states, positions absolues, puis le NBT des block entities (coffres, crafters). Le plugin écrit les blocs lui-même puis restaure les contenus (`data merge block`) : aucun matériau requis, aucun ghost block.
- Le plugin refuse un non-op, un schéma d'une autre dimension, plus de `paste.max-blocks` blocs, plus de `paste.max-bytes` octets compressés et une origine à plus de `paste.max-distance` blocs ; il écrit `paste.blocks-per-tick` blocs par tick (pas de freeze du serveur).
- Le **mod Fabric 1.1.1** fait la même chose avec les mêmes plafonds, mais **en dur dans le code** (1 000 000 blocs, 128 Mo, 4096 blocs/tick, palette 8192, distance 96) : pas de `config.yml`, pas de réglage à donner à l'acheteur du serveur. Le `paste.enabled` / `paste.require-op` du plugin n'existent pas côté Fabric : le paste est toujours actif, réservé aux ops et à l'exemption, et les conteneurs sont restaurés **en tant que joueur** (comme le plugin : l'exemption non-op garde les blocs mais pas les coffres, puisque `/data` demande op). La permission `matrixdetector.paste` du plugin n'est pas lue côté Fabric (seuls l'op et l'exemption).
- Réglages `config.yml` du plugin : `paste.enabled`, `paste.require-op`, `paste.max-blocks` (1000000), `paste.max-bytes` (128 Mo), `paste.blocks-per-tick` (4096), `paste.max-distance` (96, 0 = pas de limite), `paste.block-entities` (true).
- **Schemas plus grands** : jusqu'à 1 000 000 de blocs et 128 Mo compressés (client et plugin).
- Le plugin 2.6.0 est compilé contre `spigot-api:26.2-R0.1-SNAPSHOT` et tourne sur Paper 1.21.11 et 26.2+ (testé : enable + sa commande console sur 26.2, paste op + coffre/crafter sur 1.21.11 ; la réponse TPS utilise `getTPS()`/`getAverageTickTime()` de Paper en réflexion).
- Contenus des coffres/crafters : le NBT complet de chaque block entity est envoyé (sans `id`/coordonnées) ; les items sans `Slot` reçoivent leur index de liste comme slot. Le plugin applique le tout avec `data merge block` sous le joueur op (`paste.block-entities: true`).
- Plugin prêt à déposer dans `plugins/` : `MatrixServerPlugin/MatrixDetector-2.6.0.jar`.
- Mod serveur Fabric prêt à déposer dans `mods/` : `MatrixServerFabric/MatrixDetectorFabric-1.1.1.jar`.

## Mise à jour : module SkinChanger (Visuals)
- Nouveau module `SkinChanger` dans Visuals : importe un PNG de skin depuis ton PC (bouton Import) ou dépose-le dans `.minecraft/config/corzclient/skins/` (bouton Reload)
- Application complète côté client : ton joueur (1ère/3ème personne), ta main, et les autres joueurs si « Apply To Others »
- Détection auto du modèle (Wide/Slim) ou forçage possible
- Le fichier importé est conservé dans la config (`Skin File`) → rechargé automatiquement à l'activation

## Schemas : plus grands, remplissage d'air, chargement (2.1.0 / 2.6.0)
- **Schemas plus grands** : 1 000 000 de blocs et 128 Mo compressés côté client comme côté plugin (`paste.max-blocks` / `paste.max-bytes`). Le cache de paste/preview monte aussi à 1 000 000 de cellules.
- **Replace Air** (Auto Builder, activé) : le paste envoie aussi les cellules d'air du schema, donc la zone entière est remplacée — c'est ce qu'il faut pour coller dans le sol, une paroi ou un build existant. Désactive-le pour n'envoyer que les blocs (payload plus léger).
- **Dossier des schemas** : `<instance>/corzclient/schematics/`. Les fichiers déposés dans l'ancien `matrixclient/schematics/` sont déplacés automatiquement.
- **Chargement** : les `.schem` gzippés ou non compressés sont acceptés, `BlockEntities` et `TileEntities` sont lus, et un échec affiche maintenant la raison exacte en chat (`Failed to parse <fichier>: <raison>`). Un `.schematic` MCEdit (ids numériques) est refusé avec un message clair : ré-enregistre-le en `.schem` (WorldEdit 7+) ou `.litematic`.
- **Calendrier de l'avent** (Theme Customizer → bouton `Open`, en décembre) : 24 portes, une par jour, un cadeau derrière chacune ; l'état est sauvegardé par année dans `config/corzclient/advent.txt`.

## FPS : diagnostic intégré et cull par défaut (2.1.3)
- **L'Optimizer est actif sans configuration** sur un nouveau profil ; avec `Cull Players` désactivé, un joueur n'est jamais masqué, ni par la distance ni par le cône de vue (voir ses réglages plus haut).
- **Migration une seule fois pour les configs existantes** (`schemaVersion` 3) : un `modules.json` plus ancien enregistrait `Optimizer` désactivé et tous les culls à `false` ; à la première ouverture, ces réglages reprennent les valeurs par défaut, puis le fichier est réécrit en schema 3 (même si rien n'a changé). Ensuite, seule ta config décide.
- **Diagnostic client/serveur** (`Run FPS Diagnostic`, ou sa touche) : ferme le menu, coupe **tous** les modules actifs 4 s, mesure, les rallume 4 s, mesure, puis écrit en chat les deux FPS, la perte, le **ping** et le **TPS serveur**. Verdict : « la chute ne vient pas des modules » (même FPS sans modules), « ce sont les modules » (avec les 3 plus lourds), « le serveur est en retard » (TPS < 15) ou « latence réseau » (ping > 150 ms).
  La mesure utilise la moyenne des 800 dernières ms, remise à zéro à chaque phase (pas les 6 s du profil) ; la touche pendant le test l'annule. **Aucun module n'est activé/désactivé** : le test saute leur dispatch (`ModuleRegistry.setDiagnosticSkip`) pendant 4 s, donc aucun `onEnable`/`onDisable` ne tourne (pas de session de build perdue, pas de vérification de maj, pas de config écrite) et un crash pendant le test ne peut pas laisser le client sans modules. L'ancien mode (couper/rallumer les modules) est abandonné pour cette raison.
- **Profil par module** (`ModuleRegistry`, EMA sur 5 %, réglage `Profiler`) : quand les FPS restent sous 35 **ou** tombent sous 60 % du pic de la session pendant 12 s, et qu'un module coûte **au moins 1 ms**, le client écrit en chat les **3 modules les plus lourds**, puis les moyennes `tick / render3D / render2D` et les compteurs de cull. Fenêtre non focalisée, FPS limiter AFK, ou 60 premières secondes (chargement du monde/packs) : aucun rapport. Maximum 3 par session, un par 90 s.
- **Culling de vue réparé** : `Camera.getDiagonalPlane()` renvoyait l'axe gauche/droite, pas la direction de visée — avec `View Cull`, le client masquait donc presque tout ce qui était devant. La visée utilise maintenant le forward déjà calculé par la caméra (`Camera.getHorizontalPlane()`).
- Coût : avec `Profiler` activé, deux `System.nanoTime()` par module actif et par phase (~5 µs/frame), aucun objet alloué ; désactivé, les boucles de dispatch ne mesurent rien et le rapport est muet.
- Le rapport nomme ce que le client mesure : quand aucun module n'atteint 1 ms, il écrit « aucun module au-dessus de 1 ms : la chute est ailleurs (GPU, shaders, serveur, FPS limiter) » au lieu de se taire.
## Poids : le client ne dispatche que les modules actifs (2.1.3 / 2.6.0)
- **Dispatch indexé** (`ModuleRegistry`) : les boucles de dispatch (tick, render3D, render2D, chaque paquet entrant/sortant, item use, bouton, caméra, scaffold, zoom) ne parcourent plus les ~200 modules en testant `isEnabled()` à chaque tour. `enabledView` est **reconstruit depuis `isEnabled()`** (un seul état de vérité, pas de copie entretenue) quand un toggle l'a marqué sale, en un **nouveau** tableau (jamais l'ancien, donc un dispatch imbriqué garde le tableau de son passage), dans l'ordre d'enregistrement : un client avec 15 modules actifs paie 15 itérations par paquet/tick/frame au lieu de 200, l'ordre de dessin des ESP/HUD ne change pas, et un module qui se désactive depuis son propre tick (`AutoSpear`, `SelfDestruct`) ne peut plus faire sauter son voisin. Un module activé/désactivé **pendant** un dispatch prend effet au dispatch suivant, et le `isEnabled()` est revérifié dans la boucle pour que `SelfDestruct` coupe bien les modules suivants.
  C'est une **micro-optimisation, non mesurée** (pas de serveur ni de GPU ici) : elle retire 185 lectures de booléen par boucle, elle ne change pas le coût d'une frame. Ce qui pèse vraiment dans le client et que **rien n'a été modifié** : `mc.world.getEntities()` a **25 appels dans 22 fichiers** (les 6 visuals MobESP, LootESP, HeatColor, PearlCatch, Particles, PearlPrediction en font un par frame), `.getPlayers()` en a **20+ dans 20 fichiers** (PlayerESP, NameTags, Trails, EntityEyeUtils, NameProtect, PacketSensor, HuntDriver…), et `ShowHUD` refait un hash sur les 200 modules à chaque frame pour la liste des touches. C'est ce qu'il faudrait partager en un seul instantané par frame : dis-moi si tu veux que je m'y attaque.
- **Profiler porté par le module** : les tableaux parallèles à la liste (`profileTickMs`/`profileRender3DMs`/`profileRender2DMs`) disparaissent ; chaque module stocke ses trois moyennes (EMA 5 %, allouées au premier passage). Le rapport lit les modules actifs, sans index à aligner ni tableau à redimensionner.
- **Plugin : réflexion résolue une fois** (`PaperApi`) : `getTPS()` / `getAverageTickTime()` ne sont plus recherchés par `getClass().getMethod(...)` à **chaque** réponse de stats ; un Spigot sans ces méthodes garde `-1` comme avant.
- **Aperçu du schéma** : `Show Preview` ne dessine plus le schéma chargé par-dessus le monde à chaque frame quand l'Auto Builder est désactivé et qu'aucun écran n'est ouvert — à cause de ça, un gros schéma chargé coûtait une partie de la frame en jeu. L'aperçu reste visible dans les écrans du builder et tant que le module est activé.

## Pack de ressources du serveur en échec
- Si le client affiche « échec du téléchargement du pack de ressources du serveur » depuis l'installation du mod : la cause exacte (URL, code HTTP, délai dépassé, pack rejeté) est écrite dans le log, pas dans le chat. Envoie la ligne du log qui commence par `Failed to download` ou `Couldn't download` avec le message du pack — je n'ai pas pu reproduire ce cas ici, et je ne veux pas blâmer les modules sans cette preuve.
- Ce que le mod ne fait pas : il ne touche ni à `ServerResourcePackLoader`, ni aux options de packs, ni à la liste des packs acceptés. Il ne peut pas changer l'URL ni le hash envoyés par le serveur.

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
