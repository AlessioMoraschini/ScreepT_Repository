## 0.9.137 - 2027-01-02

> Rien ne se perd, deuxième partie : textes non enregistrés, chats, notes et mises à jour

### Improved
- **Après un plantage ou une fermeture forcée, les onglets reviennent**, y compris ceux des fichiers enregistrés, avec le même au premier plan.
- **Mise à jour :** si elle est interrompue, ScreepT revient à l'ancienne version ou termine la nouvelle. Au tout dernier instant il peut encore s'arrêter avec le lien pour le télécharger à nouveau : vos données restent.
- L'enregistrement sur un fichier existant demande maintenant confirmation aussi pour les PDF, journaux, notes et enregistrements audio, et ScreepT prévient si un autre programme a modifié un fichier.
- Ouverture, enregistrement, mise en forme et remplacement plus rapides sur les gros fichiers ; les onglets, journaux et fenêtres fermés occupent moins de mémoire.

### Fixed
- **Les textes jamais enregistrés** d'un nouvel onglet pouvaient être supprimés au démarrage suivant, sans question, si une autre copie de ScreepT était ouverte entre-temps, si un autre fichier de réglages était utilisé ou si les réglages ne pouvaient pas être écrits.
- **Chat sécurisé :** les messages arrivés pendant la fermeture pouvaient être perdus alors qu'ils étaient indiqués comme remis ; au-delà de 200 messages en attente, tous n'étaient pas gardés ; à la réouverture ils pouvaient être dans le désordre.
- **Chat sécurisé, vie privée :** la photo de profil pouvait contenir le lieu de la prise de vue. Celle déjà choisie est nettoyée aussi.
- **Panneau shell :** appuyer de nouveau sur Exécuter sans cliquer dans le texte pouvait lancer la commande sans sa dernière lettre. Les réponses à un programme qui pose une question lui parviennent, une seule fois.
- **Images clés :** en recréer une avec « écraser » supprimait l'ancienne avant que la nouvelle soit prête.
- **Sécurité des mises à jour :** un fichier illisible passait le contrôle de son empreinte, et d'autres fichiers de programme du dossier pouvaient être chargés au démarrage. Seuls les fichiers vérifiés sont utilisés.
- **Réglages :** ScreepT ne démarrait pas si le fichier de réglages manquait ou était abîmé, ou après l'importation de ceux d'une autre version. Deux copies ouvertes n'effacent plus mutuellement les entrées du coffre et les notes.
- **Mettre en forme** pouvait modifier le texte dans certains langages (chaînes sur plusieurs lignes, yml, SQL, JSP...). Dans le doute, il est laissé tel quel.
- **Base64** perdait les emojis et les accents ; chiffrer ou décoder un texte supprimait les espaces au début et à la fin.
- **LogSearch :** `"-Xmx"` entre guillemets masquait les lignes au lieu de les trouver ; certaines expressions avec crochets oubliaient des lignes.
- **Arborescence :** Supprimer dans le menu contextuel pouvait agir sur le fichier sélectionné auparavant.
- **Notes rapides, Markdown, macros, calculatrice :** plusieurs cas de texte perdu ou de résultat faux.
- **Images :** la conversion par lots et le nettoyage des métadonnées pouvaient remplacer d'autres originaux ; TIFF à plusieurs pages et PSD transparents.
- « Générer au hasard » à partir d'un mot ne faisait souvent rien. Avec des claviers étrangers, AltGr et une lettre pouvaient ouvrir un outil pendant la frappe.
- La fin d'un fichier écrit sur une seule ligne très longue ne bloque plus l'éditeur. En ouvrir un de 1 Mo reste lent.

## 0.9.136 - 2027-01-01

> Chat sécurisé : réponses, réactions, photos préparées, et plus besoin d'être en ligne ensemble

### New
- **Chat sécurisé : répondez à un message et réagissez avec un emoji.** Clic droit sur un message. Cela marche aussi avec l'application Android ; les anciennes versions les voient comme du texte.
- **Chat sécurisé : les photos et les vidéos sont préparées avant de partir** : plus petites si vous voulez, et sans le lieu, la date ni l'appareil photo.
- **Chat sécurisé : les fichiers et les invitations attendent celui qui n'est pas en ligne** et partent tout seuls, même après la fermeture de ScreepT. Un fichier ou un message en attente peut être arrêté.
- **En administrateur (Windows), les fichiers glissés depuis l'Explorateur sont acceptés**, et les recherches par nom et par contenu et le filtre de l'arborescence sont plus rapides sur les grands disques NTFS.
- Le titre et un bouclier en haut à droite montrent avec quels droits tourne ScreepT.

### Improved
- Code Comparator fonctionne avec Java 17 et suivants.
- Chat sécurisé : beaucoup de messages à la fois ne bloquent plus la fenêtre, et les fichiers d'un chat enregistré ne sont lus qu'au besoin : moins de mémoire.
- Chat sécurisé : les anciennes adresses d'un contact qui change souvent de réseau ne s'accumulent plus, la connexion est donc plus rapide.

### Fixed
- **Chat sécurisé, vie privée :** les photos HEIC, WebP, AVIF, TIFF et RAW pouvaient partir avec le lieu de la prise de vue. Elles sont maintenant nettoyées, ou ScreepT dit qu'il ne peut pas. Le nettoyage est toujours réactivé pour les fichiers suivants.
- **Chat sécurisé :** un fichier était perdu si vous fermiez le chat pendant son envoi ; les fichiers arrivaient dans un autre ordre ; un long lien rendait tout le message illisible ; un message en attente partait même après sa suppression.
- **Chat sécurisé :** « Supprimer pour tous » pouvait enlever un autre message avec les mêmes mots ; une réaction pouvait passer à un autre message ; une réponse perdait sa citation quand vous regardiez un autre chat.
- **Chat sécurisé :** un chat enregistré endommagé est réparé, sans perdre ce qui arrive ensuite.
- **Redémarrer puis Annuler** avec des fichiers non enregistrés redémarrait quand même. Si vous refusez les droits d'administrateur, ScreepT revient comme avant.
- **Les textes récupérés après un plantage** ne recouvrent plus un fichier modifié entre-temps : ils s'ouvrent dans leur propre onglet.
- Image Studio : un JPEG endommagé pouvait être dit propre alors qu'il gardait ses métadonnées.
- LogSearch : il prévient quand un log UTF-16 n'est affiché qu'en partie parce que le disque est plein, et supprime les copies temporaires laissées par un plantage.

## 0.9.135 - 2026-12-31

> Plus rien ne se perd : textes non enregistrés, chats, noms et accents

### New
- **Éditeur de fichiers : les textes non enregistrés reviennent après un plantage.** Toutes les 30 secondes, ils sont copiés à part, dans le dossier de données ScreepT de votre utilisateur (en clair, jamais les onglets chiffrés) ; une fermeture normale efface les copies. Cela suit l'option d'enregistrement automatique des fichiers temporaires.
- **LogSearch lit les journaux UTF-16** (PowerShell, SQL Server...), même pendant qu'ils grandissent. La recherche dans les fichiers trouve aussi les textes des fichiers UTF-16.
- Un double clic sur un PDF l'ouvre dans sa visionneuse, si la visionneuse PDF et Tesseract sont installés.
- CreepT : les propriétés principales du format de fichier ont désormais une preuve vérifiée par ordinateur en Lean 4 (la conception, pas le code). Voir l'article dans le guide.

### Improved
- **Chat sécurisé : les nouveaux chats sont enregistrés sur ce PC dès le début**, chiffrés, et ce que vous recevez est écrit aussitôt. Si un chat non enregistré allait perdre des messages, ScreepT le demande avant de fermer.
- Beaucoup plus de textes traduits dans toutes les langues et des erreurs plus claires : quand internet manque, le chat et les plugins le disent.
- Textes difficiles ou impossibles à lire avec le thème clair, caractères chinois et japonais affichés en carrés, noms coupés avec un zoom de 125 % ou plus.
- Les questions dangereuses (fichiers supprimés pour toujours, images clés) ont Non comme réponse prête.

### Fixed
- **Enregistrer sous** changeait le nom écrit (`app.properties` devenait `app.txt`) et l'éditeur ajoutait une fin de ligne qui n'existait pas.
- **Éditeur de fichiers :** frappe très lente avec la carte ouverte ; une fenêtre qui n'apparaissait jamais si un fichier de la dernière session était illisible ; noms avec virgule perdus des fichiers récents ; le même fichier dans deux onglets.
- **CreepT :** l'interruption n'arrêtait pas les modes modernes ; sous Linux et Mac, rien ne se passait dès la deuxième fois ; l'importation d'un espace de travail chiffré ne fonctionnait pas.
- **Dans une autre langue que l'anglais, des données pouvaient apparaître traduites :** cellules d'une feuille, noms de fichiers, résultats de commandes.
- **Calculatrice :** résultats faux dans des suites comme 8-3-2, dans les équations et dans la différence entre deux dates.
- **Image Studio :** erreurs de mémoire avec les photos d'un téléphone, un filtre toujours noir.
- **Charger la configuration** acceptait n'importe quel fichier et réinitialisait toutes les options.
- **Console :** accents abîmés dans les noms et les erreurs ; Arrêter laissait le programme en marche.
- LogSearch : pendant la frappe, chaque lettre sautait au résultat suivant.
- Chat sécurisé : le nom du compte Windows était proposé, et envoyé aux groupes, comme votre nom.
- Markdown Viewer et Code Comparator (mettez à jour les plugins) : enregistrer un fichier dans l'ancien encodage de Windows abîmait ses accents.

## 0.9.134 - 2026-12-30

> Une nouvelle maison pour le chat, des notes à plusieurs, Google Drive retrouvé

### New
- **Notes rapides, workspaces dans des workspaces.** Jusqu’à quatre niveaux, comme des dossiers, à choisir dans un arbre, avec les favoris et les derniers utilisés en haut.
- **Notes rapides, workspaces partagés.** Plusieurs personnes écrivent dans les mêmes notes grâce à un dossier que toutes voient (Google Drive, OneDrive, Dropbox, disque réseau), sans donner de compte à ScreepT. Cela marche aussi sans connexion et tout est réuni ensuite ; si deux personnes changent la même note, les deux textes restent. Dans ce dossier les notes sont du texte simple : qui le voit peut les lire.
- Éditeur de fichiers : workspaces favoris, en haut du menu des workspaces.
- Chat sécurisé : sauvegarde et restauration des clés, contacts, groupes et chats enregistrés dans un seul fichier chiffré, le même sur PC et Android.
- Chat sécurisé : confirmations de lecture, que l’on peut désactiver.
- Chat sécurisé : le trafic du jour utilisé sur le serveur, dans les réglages et avant d’envoyer un fichier. Politique de confidentialité en un clic.

### Improved
- **Chat sécurisé, serveur nouveau et bien plus rapide :** `https://chat.am-design-development.com/v1`, ouvert à tous, avec un [code open source](https://github.com/AlessioMoraschini/scpt-link-relay). Qui avait le serveur de ScreepT y passe tout seul, toute autre adresse reste. **Vous et vos contacts devez utiliser le même serveur : ils doivent aussi mettre à jour** (0.6.7 ou plus récent sur Android).
- Chat sécurisé : supprimer pour tous marche aussi avec les fichiers et les groupes. Une nouvelle clé demande un mot de passe d’au moins 16 caractères et montre sa robustesse.
- Les remerciements citent Agostino Buttarelli, ami et premier vrai testeur de ScreepT.

### Fixed
- **Google Drive et autres disques qui arrivent tard.** Si le disque n’est pas prêt au démarrage de ScreepT, le workspace, les récents et les fichiers ouverts ne sont plus perdus : ils s’ouvrent tout seuls quand il est là, même si sa lettre ou le chemin d’un dossier partagé a changé.
- Chat sécurisé : un fichier envoyé juste au moment où l’autre côté rendait la ligne pouvait se perdre.
- Éditeur de fichiers : le collage en bloc marche à nouveau avec Java 9 et plus récent.

## 0.9.133 - 2026-12-29

> De la place pour bien plus de monde sur le même serveur

### Improved
- **Chat sécurisé, des lignes seulement au besoin.** Un chat qui passe par le serveur n'occupe une ligne que pendant que vous écrivez, envoyez un fichier ou qu'un groupe a des nouvelles, et la rend après environ trois minutes de silence. Avant, chaque paire de contacts avec ScreepT ouvert en gardait une, même sans se parler. Vous voyez toujours qui est là, le premier message après un silence peut prendre une ou deux secondes de plus, et un fichier attend la ligne tout seul.
- **Groupes.** Les nouvelles arrivent aussi aux membres qui n'ont pas de ligne à ce moment-là, même par un ami commun.
- **Supprimer pour tous** fonctionne aussi sans ligne.
- Fonctionne avec les versions précédentes : la ligne n'est libérée qu'entre deux appareils qui ont tous les deux celle-ci (0.6.4 sur Android).

## 0.9.132 - 2026-12-28

> Toujours en contact

### New
- Chat sécurisé : écris aussi à qui n'est pas là. Si le chat peut utiliser le serveur, tes messages y attendent, scellés (il ne peut pas les lire), et ton contact les trouve un instant après avoir ouvert ScreepT, même si ton PC est alors éteint. Ils sont effacés du serveur dès leur arrivée, au plus tard après 30 jours. Il faut aux deux cette version (0.6.2 sur Android), le serveur autorisé pour ce chat et avoir été en ligne ensemble une fois depuis la mise à jour. Les fichiers et les groupes demandent toujours que les deux soient en ligne, ou le relais du groupe.

### Improved
- Éditeur de fichiers : la police par défaut est de nouveau Consolas. Qui était passé à la nouvelle avec la 0.9.131 la retrouve ; toute autre police reste.
- Chat sécurisé : chaque message dit où il est (pas encore envoyé, sur le serveur, arrivé), et un chat avec des messages en attente explique pourquoi et quoi faire, avec un bouton.
- Le relais démarré depuis ScreepT explique dans sa fenêtre ce qu'il est, comment s'en servir et qui peut l'utiliser, et montre combien de chats y passent. Il a aussi des limites par adresse : une seule personne ne peut pas le remplir.
- Chat sécurisé : plus besoin de reconnecter à la main. À l'ouverture du chat, au choix d'un contact ou au réveil du PC, les lignes qui ne sont vivantes qu'en apparence sont trouvées et refaites en quelques secondes, même si l'autre a changé de réseau ou d'adresse. Sans rien toucher, il s'en aperçoit seul en une demi-minute environ (il faut cette version des deux côtés, et le serveur 0.1.4).
- Chat sécurisé : quand le serveur ne laisse entrer que ceux qui ont le code d'accès (il est encore en développement), ScreepT le dit, avec l'endroit où écrire le code et que faire sans. Quand le serveur est occupé, le chat attend au lieu de tomber.
- Chat sécurisé : le relais démarré sur ce PC montre les adresses à envoyer, pour le même réseau et de dehors, chacune avec son bouton Copier. Avec UPnP, il demande aussi au routeur d'ouvrir le port.
- La page d'accueil a aussi un bouton pour le chat sécurisé.

### Fixed
- Chat sécurisé : deux contacts dont la ligne tombait au mauvais moment pouvaient se chercher sur le serveur sans jamais se rencontrer.

## 0.9.131 - 2026-12-28

> Tout d'un coup d'œil

### New
- Chat sécurisé : les nouveaux chats et invitations marchent aussi hors de chez toi, même avec les données mobiles. Vous vous connectez d'abord directement ; si ça échoue, le chat passe tout seul par le SCPT Link Server, qui ne voit jamais ce que vous écrivez. Pour ne jamais l'utiliser, décoche une case dans Réglages > Serveur. Les chats déjà présents restent comme tu les as réglés. Et qui a un nom d'utilisateur sur le même serveur s'invite par son nom, sans rien copier. Les noms d'utilisateur gardent leurs majuscules.
- Chat sécurisé, Réglages > Connexion : un bouton démarre un relais sur ce PC, dans sa propre fenêtre. Il reste allumé jusqu'à ce que tu la fermes, même sans ScreepT, et il n'y en a jamais plus d'un.
- Chat sécurisé : quand une connexion échoue, il dit pourquoi (chat fermé, réseaux différents, personne ne répond, invitation plus valable, contact non reconnu) et quoi faire. Il signale aussi un appareil de ton réseau qui appelle sans cesse sans être dans tes contacts.
- Chat sécurisé : Paramètres > Connexion montre si le pare-feu de ce PC laisse entrer le chat et l'ouvre (ou retire les règles) d'un bouton, sous Windows et Linux (ufw, firewalld). Rien ne change sans ta demande.
- Éditeur de fichiers, panneau Structure (Alt+O) : classes, fonctions et titres du fichier toujours à côté du texte, avec un filtre ; il suit le curseur. Aussi pour JSON, XML et HTML.
- JSON et XML : la première erreur est soulignée pendant la saisie, avec ligne, colonne et raison. Dans le menu Texte : vérifier, mettre en forme et compacter sur une ligne.
- ScreepT vous guide dès la première minute : un accueil avec ses meilleures fonctions, puis une petite carte à la première ouverture de chaque section ou outil. Les flèches les parcourent toutes, de la plus utile. Désactivable depuis la carte ou dans les Options générales.
- Aide, Apprends-moi quelque chose de nouveau sur ScreepT : toutes les fonctions à connaître par ordre d'importance, avec précédente et suivante, prêtes à essayer.
- Nouveau thème ScreepT Neon, cyberpunk mais reposant : dans les préférences de l'interface, avec son propre thème d'éditeur (screept-neon).

### Improved
- Moins de mémoire pendant le travail : après un gros fichier ou une longue recherche, ScreepT rend la mémoire au système quand vous faites une pause ou le réduisez.
- Menu Aide rangé : guide, licence et nouveautés ensemble, puis les mises à jour, et les journaux dans leur propre menu. Page d'accueil, redémarrage et sortie sont maintenant dans Fichier.
- Aller au symbole : TypeScript est mieux reconnu et un "if" n'est plus listé comme fonction.
- Ouvrir un fichier depuis le menu contextuel de Windows est plus rapide, et avec le launcher masqué il n'y a plus qu'une fenêtre de chargement au lieu de deux.
- Éditeur de fichiers : nouvelle police par défaut, un peu plus pleine et douce (Source Code Pro si le PC l'a), aussi grande que le texte du Terminal Windows. Qui utilisait l'ancienne passe à celle-ci une seule fois ; toute autre police reste.
- Éditeur de fichiers : le zoom garde en place le texte sous la souris ; si elle est ailleurs, la ligne du curseur.
- Icônes plus petites à droite de la barre de menus.
- Plusieurs fichiers ouverts ensemble depuis Windows quand ScreepT est fermé vont dans une seule fenêtre.

### Fixed
- Windows : les fichiers avec un % dans leur nom s'ouvrent aussi depuis le menu contextuel.
- Aller au symbole : les noms du fichier ne sont plus traduits.
- Éditeur de fichiers : un onglet fermé libère sa mémoire ; avant, son texte restait en mémoire jusqu'à la sortie.
- Éditeur de fichiers : les numéros de ligne ne changent plus de taille après un zoom.
- Visionneuse Word, Excel et OpenDocument : lisible aussi avec les thèmes sombres, et les couleurs suivent le thème quand vous en changez.
- Premier démarrage : l'accueil pouvait ne pas s'afficher.
- ScreepT Light : le bouton principal des fenêtres avait un texte blanc sur blanc.
- Mises à jour : les licences des bibliothèques qui ne sont plus utilisées sont supprimées, la liste correspond à la version installée.

## 0.9.130 - 2026-12-28

> Signets et modifications à portée de main

### New
- Éditeur de fichiers, signets : Ctrl+Maj+F2 les retire tous, le clic droit dans la marge ouvre la liste avec un aperçu de chaque ligne, et la souris posée sur un drapeau montre sa position et les touches.
- Éditeur de fichiers : F7 et Maj+F7 vont à la modification suivante et précédente depuis le dernier enregistrement. Toutes ces touches se changent dans Texte, Raccourcis clavier.
- Carte du document : elle montre les lignes modifiées avec les couleurs de l'éditeur, mises à jour pendant la frappe, et les signets. La bande à côté résume tout le fichier : un clic y mène.

### Fixed
- Les signets restent sur leurs lignes quand un fichier est relu depuis le disque ; avant, ils finissaient tous sur la première ligne.
- Linux : dossiers, fichiers et pages web s'ouvrent aussi sur les bureaux sans intégration Java, le panneau réseau trouve la passerelle sans netstat, le bouton du dossier de démarrage automatique ouvre le bon, et le redémarrage en administrateur, réservé à Windows, ne peut plus laisser ScreepT à moitié fermé.

## 0.9.129 - 2026-12-28

> Voix et dictée, tout sur votre PC, et des mots plus clairs sur ce qui est encore en bêta

### New
- Dictée : vous parlez et ScreepT écrit, avec la ponctuation, dans l'éditeur de fichiers, les notes rapides et le chat sécurisé (Ctrl+Alt+Maj+Espace).
- Lecture à voix haute avec des voix naturelles en sept langues, 17 au choix : la phrase est surlignée, avec pause, saut, vitesse et volume dans une barre sous le texte.
- Voix et modèles ne se téléchargent qu'à votre demande, puis fonctionnent sans internet : aucun texte ni enregistrement ne quitte le PC. Il faut la version 2 du plugin TextToSpeech.
- Personnaliser l'interface et les outils, Voix et dictée : voix, haut-parleurs, microphone, volumes, essais et options avancées.
- Studio vocal (Plugins, Speech Plugin) : transforme un texte en fichier audio, avec la voix, la vitesse et le format de votre choix, ou des enregistrements et vidéos en texte ou sous-titres (.srt), même plusieurs fichiers à la suite. Il montre toujours où il en est et le temps restant, et ce qui est déjà écrit n'est pas perdu.

### Improved
- Menu Préférences : les réglages du launcher ont leur propre icône.
- Barre de l'éditeur de fichiers : le bouton Base64 est aussi grand que les autres et ouvre un menu pour encoder ou décoder.
- Panneau presse-papiers : le texte utilise la police et la taille de l'interface, au lieu d'une police plus grande à part.
- Moins de mémoire : environ 80 Mo de moins au repos, et beaucoup moins après avoir ouvert et fermé de nombreux fichiers. Les onglets fermés, la carte de l'éditeur et la recherche de fichiers par nom rendent maintenant tout ce qu'ils utilisaient.
- Démarrage plus rapide, surtout quand ScreepT s'ouvre dans l'éditeur de fichiers.
- Nouvelle mémoire initiale par défaut, 48 Mo au lieu de 128 : elle n'augmente que si nécessaire. Une valeur choisie par vous n'est pas modifiée.
- Crypter et le chat sécurisé disent plus clairement, avant l'usage et dans la licence, qu'ils sont en bêta, non vérifiés par des experts indépendants et sans garantie ; le code est ouvert sur GitHub.
- L'icône de Creepter dans le menu est bien visible aussi avec les thèmes sombres.
- Launcher : les boutons sont maintenant en rangées égales et symétriques, et les réglages réseau et proxy ont un bouton avec leur nom.
- Launcher : les boutons de l'icône du bureau et du menu Démarrer disent ce qu'ils font. Ils créent ou retirent le raccourci et, s'il appartient à une autre copie de ScreepT, le font passer à celle-ci : il n'y en a jamais plus d'un (Windows).
- Options génériques et Personnaliser l'interface et les outils ont à gauche l'arbre des sections ; la recherche filtre l'arbre et la page pendant la saisie.
- « Personnaliser l'affichage » s'appelle maintenant « Personnaliser l'interface et les outils », dans le menu et dans sa fenêtre : on y trouve aussi les options de l'éditeur et de la voix. Vos réglages ne changent pas.
- Dictée : les bruits comme (keyboard clicking) ne sont plus écrits, sauf si vous le demandez dans les options. La vitesse de lecture des options est celle du début de chaque lecture.
- Dictée : dites « à la ligne » ou « newline » pour aller à la ligne ; les mots se changent dans les options, pour chaque langue. Les icônes du haut-parleur et du micro sont rouges pendant leur utilisation.

### Fixed
- Un plugin installé ou mis à jour avec le launcher masqué disparaissait après le redémarrage : l'application démarre maintenant toujours avec les plugins réellement installés.
- Les fichiers ouverts puis fermés dans l'éditeur restaient en mémoire jusqu'à la fermeture de ScreepT, et chacun laissait un thread système et son dossier en cours d'utilisation.
- Recherche de fichiers par nom : fermer la fenêtre arrête maintenant la lecture du dossier.

## 0.9.128 - 2026-12-27

> Nouvelles icônes, nouveaux sons et un meilleur correcteur italien, des liens et des noms plus sûrs, et plus aucun onglet non enregistré perdu en silence

### New
- Icônes redessinées dans toute l’application, issues de la collection libre Tabler.
- Puppynoid a de nouveaux graphismes, musiques et sons ; Snake et la calculatrice ont de nouvelles images, l’application de nouveaux sons.

### Improved
- Page d’accueil : les boutons sont en haut et toujours présents. L’assistant s’ouvre en bas, grandit jusqu’aux boutons puis défile (molette, PgPréc, PgSuiv).
- Correcteur italien : un dictionnaire bien plus riche, et les mots avec apostrophe (l'amico, dell'acqua) sont reconnus.
- Les liens des documents n’ouvrent que des pages, des e-mails et des documents, jamais des programmes ni des dossiers réseau.
- Les noms reçus dans le chat sécurisé sont nettoyés avant d’être affichés ; le relais a des limites de mémoire et associe correctement les reconnexions.
- Les mises à jour et le redémarrage utilisent le Java avec lequel ScreepT tourne : inutile d’en avoir un installé sur le PC.
- Guide complet en italien ; liste complète des bibliothèques et de leurs licences.

### Fixed
- À la fermeture, un nouvel onglet jamais enregistré pouvait être perdu sans question.
- Calculatrice : avec le thème sombre, les messages d’erreur étaient illisibles ; leurs textes sont aussi plus clairs.
- Puppynoid : la fenêtre était coupée, et le son pouvait sembler activé alors qu’il était coupé.
- Le mot de passe du proxy n’est donné qu’au proxy.
- XML : la mise en forme conserve le texte mixte et les espaces, et un fichier ne peut plus en lire d’autres.
- Chemins avec doubles espaces, et scripts, liens et terminal sous Linux et macOS.
- Langages personnels : C++ et C# ne partagent plus le même fichier.

## 0.9.127 - 2026-12-26

> Les fenêtres s’ouvrent bien plus vite, un thème clair rejoint le sombre, et plusieurs façons de perdre une note ou de prendre les mauvais fichiers ont disparu

### New
- **ScreepT Light** : le jumeau clair de ScreepT Dark, dans Préférences > Personnaliser l’affichage > Style de l’interface. Le style par défaut ne change pas.
- Chat sécurisé : celui qui invite choisit la durée de l’invitation, de 10 minutes à 24 heures.

### Improved
- Les fenêtres s’ouvrent bien plus vite la première fois : éditeur, Creept, préférences, Image Studio, utilisation du disque. Réduit, ScreepT n’utilise presque pas le processeur.
- Rechercher dans les fichiers : une fenêtre plus claire (quoi, où, options). La recherche par nom répond pendant la lecture du dossier et le dit quand rien n’est trouvé.
- « Enregistrer sous » continue avec le nouveau fichier : les enregistrements suivants y vont et le premier reste tel quel. Un fichier ouvert dans un autre onglet n’est pas écrasé.
- Supprimer par extension ignore la casse : jpg vaut aussi pour JPG.
- Le convertisseur multimédia et la barre du bas de l’éditeur sont plus lisibles ; les titres des fenêtres et beaucoup de textes restés en anglais sont traduits.

### Fixed
- Notes rapides : une note avec certains caractères collés du web disparaissait au redémarrage ; un fichier de notes illisible est mis de côté au lieu d’être écrasé.
- Presse-papiers : un texte impossible à enregistrer était perdu en changeant de fichier.
- Rechercher dans les fichiers : les filtres pouvaient inclure ou ignorer les mauvais fichiers.
- Export d’un espace de travail : s’il n’existait plus, celui choisi avant était exporté.
- Fichiers zip : un fichier illisible était ignoré sans rien dire.
- Chat sécurisé : celui qui invite par un relais s’en souvient aussi, et les deux se retrouvent quand la ligne tombe.

## 0.9.126 - 2026-12-26

> Démarrage plus rapide et prise en main plus facile : la page d’accueil ouvre ce dont vous avez besoin, menus et options sont clairs et les mots de passe erronés sont expliqués

### New
- Page d’accueil : six boutons pour écrire, ouvrir un fichier, chercher dans les fichiers, chiffrer, ouvrir vos mots de passe et lire le guide.
- Menu Fichier : nouveau fichier, ouvrir, enregistrer et enregistrer sous (Ctrl+O fonctionne depuis chaque page). Les entrées de configuration sont maintenant dans les Préférences, sous Configuration (avancée).
- Coffre de mots de passe : sans coffre, la fenêtre explique ce que c’est et comment créer le premier.

### Improved
- ScreepT et son launcher démarrent beaucoup plus vite : sur notre PC de test, la fenêtre est prête en environ la moitié du temps.
- Launcher : les options de démarrage ne montrent que l’essentiel, le reste est dans les options avancées ; la fenêtre des prérequis dit clairement s’il manque quelque chose.
- Creept : avant de déchiffrer, vous choisissez entre un dossier et "seulement jusqu’à la fermeture de ScreepT" ; en cas d’échec, le message dit pourquoi (mot de passe erroné, par exemple) et aucun dossier vide ne reste.
- Creept : les phrases longues sont acceptées comme bons mots de passe ; "Password1234" ne paraît plus robuste.
- Options : noms plus clairs.
- Éditeur de texte : les nouveaux fichiers commencent en texte simple ; le champ de mot de passe vide n’est plus rouge.

### Fixed
- Les modifications des fichiers déchiffrés seulement jusqu’à la fermeture de ScreepT étaient perdues à la sortie sans avertissement.
- Éditeur de texte : le mot de passe était lisible à l’écran quand on atteignait le champ au clavier.
- Ouvrir un fichier pouvait remettre, dans le fichier de configuration, les options telles qu’elles étaient au démarrage de ScreepT.
- Éditeur de texte : un fichier illisible (verrouillé par un autre programme, par exemple) est signalé, au lieu de s’ouvrir comme onglet vide.
- Coller des fichiers dans l’arborescence demande avant de remplacer ceux déjà présents ; une copie incomplète est signalée.
- Image Studio : enregistrer une image plus petite sur une plus grande laissait des restes de l’ancienne ; à la sortie, une question est posée pour les images non enregistrées.
- Ouvrir un fichier quand ScreepT est lancé amène sa fenêtre au premier plan, et après un plantage ScreepT se rouvre normalement.
- Launcher : les fichiers avec des accents ou % dans le nom s’ouvrent ; le Java choisi à la main et le proxy sont mémorisés.
- Launcher : une confirmation pouvait s’ouvrir derrière sa fenêtre ; "Réinitialiser" ne rétablissait pas le ramasse-miettes.
- Mises à jour : si un fichier est utilisé, vous pouvez réessayer, au lieu d’obtenir une mise à jour incomplète.
- Plugins : un téléchargement pouvait échouer sur un PC très occupé.
- Les messages de plusieurs lignes perdaient leurs retours à la ligne.
- La vitesse de la lecture vocale revenait à 100 à chaque démarrage.

## 0.9.125 - 2026-12-26

> Fichiers mieux protégés : enregistrer, renommer et supprimer ne peut plus faire perdre de données, et OneDrive ne provoque plus de fausses questions "fichier modifié"

### Improved
- Coffre de mots de passe : la fenêtre des boutons jaunes est refaite : champs clairs, progression pendant le déverrouillage, titre et utilisateur de chaque entrée, recherche avec les flèches et Entrée.
- Éditeur de texte : si l’encodage du fichier ne peut pas contenir certains caractères, l’enregistrement propose UTF-8 au lieu d’écrire "?".
- Textes secondaires plus lisibles dans toutes les fenêtres, en thème sombre et clair ; les textes coupés dans certaines fenêtres (nettoyage des métadonnées, propriétés du fichier, jeux de couleurs) s’affichent en entier.
- La suppression de fichiers dans l’arborescence indique ceux qui n’ont pas pu être supprimés.

### Fixed
- Éditeur de texte : avec OneDrive et des programmes similaires, la question "fichier modifié, recharger ?" revenait même si le contenu n’avait pas changé.
- Éditeur de texte : un enregistrement échoué (disque plein, par exemple) pouvait perdre le fichier et être annoncé comme réussi. L’ancien contenu est désormais conservé jusqu’à l’écriture complète du nouveau.
- Renommer un fichier en changeant seulement la casse pouvait le supprimer sous Windows.
- Supprimer par extension : un élément vide dans la liste supprimait tous les fichiers ; annuler donnait une erreur.
- La suppression d’un dossier ne suit plus les liens et jonctions vers d’autres dossiers.
- Éditeur de texte : appliquer les options désactivait le correcteur orthographique, et les mots ajoutés au dictionnaire étaient perdus à chaque fermeture.
- Fermer l’application après un "tout enregistrer" échoué ne perd plus en silence le texte non enregistré.
- Après quelques erreurs, l’application n’affichait plus les suivantes.

## 0.9.124 - 2026-12-24

> Chat sécurisé refait : une seule fenêtre simple pour les personnes et les groupes, chats supprimables, non lus conservés et chats qui survivent à un changement d’adresse

### New
- Chat sécurisé : clic droit sur un chat pour le supprimer avec tout ce qu’il a sur ce PC ; pour un groupe, cela signifie le quitter. Une confirmation dit ce qui est perdu.
- Chat sécurisé : les messages non lus sont en gras avec un nombre dans la liste, même après avoir fermé et rouvert le chat ; la fenêtre montre la dernière présence d’une personne.
- Chat sécurisé : à chaque accès, un avis indique où sont les données sur ce PC et prévient que le même dossier contient aussi votre clé privée. « Que contient-il ? » explique fichier par fichier ce qu’il ne faut jamais supprimer.
- Chat sécurisé : les réglages permettent d’exporter une copie de votre clé privée, après un avertissement qui explique comment la garder en sécurité. La copie reste protégée par son mot de passe.
- Chat sécurisé : jusqu’à 6 personnes ou groupes peuvent rester en haut de la liste, avec une étoile. Clic droit sur un chat > Ajouter aux favoris.
- Chat sécurisé : les avis sur les personnes injoignables disent quand il n’y a rien à faire et quand il faut une nouvelle invitation, avec les noms et aussi pour les groupes. Avec un serveur ou un relais, ils ne demandent jamais d’invitation.
- Chat sécurisé : le guide existe aussi en italien, et les messages qui apparaissaient en anglais suivent maintenant la langue de l’application, même si elle change avec le chat ouvert.
- Chat sécurisé : quand l’adresse de ce PC change, vous êtes prévenu et vos contacts apprennent seuls la nouvelle. Une nouvelle invitation à quelqu’un que vous connaissez déjà continue le même chat, reconnu par sa clé.

### Improved
- Chat sécurisé : personnes et groupes dans une seule fenêtre et une seule liste, avec des boutons clairs ; un seul endroit accepte toutes les invitations et les fenêtres s’ouvrent à la bonne taille. Ce dont peu de gens ont besoin est dans les options avancées.
- Chat sécurisé : les demandes d’entrée et les votes des groupes restent visibles en haut jusqu’à votre réponse ; un groupe dit toujours ce qu’il attend.
- Chat sécurisé : un message perdu avec une connexion coupée est renvoyé, jamais deux fois.
- Chat sécurisé : le guide est réécrit, court et pas à pas, avec quoi faire quand quelque chose ne marche pas.
- Le guide ouvert depuis une fenêtre a un bouton Agrandir (F11) et est plus grand ; les images du chat sécurisé sont plus grandes et plus nettes.

### Fixed
- Chats de groupe : les demandes d’entrée et de lecture des anciens messages n’arrivaient pas toujours aux autres, et par un relais les votes ne s’additionnaient pas.
- Chats de groupe : qui partait puis revenait pouvait rester sans lire ni les anciens messages ni les nouveaux.
- Éditeur de texte : après l’ouverture d’un résultat de la recherche dans le contenu des fichiers, la ligne trouvée pouvait rester affichée par-dessus les onglets et le reste de la fenêtre.
- Éditeur de texte : avec une très longue chaîne sur une seule ligne, comme dans beaucoup de fichiers JSON, une sélection ou un résultat de recherche pouvait dessiner le texte par-dessus l’arborescence des fichiers.

## 0.9.123 - 2026-12-21

> Nouveau : la fusion de PDF peut écrire le nom du fichier sur chaque page et prendre des dossiers entiers ; guides animés pour le chat sécurisé

### New
- Éditeur PDF, Fusionner : peut écrire le nom du fichier d’origine sur chaque page du résultat, en haut ou en bas et à gauche, au centre ou à droite (icônes comme dans Word dans la fenêtre de fusion).
- Éditeur PDF, Fusionner : Ajouter... accepte aussi les dossiers et prend tous les PDF trouvés, avec l’option d’inclure les sous-dossiers. Un PDF déjà dans la liste n’est jamais ajouté deux fois.

### Improved
- Chat sécurisé : le guide s’ouvre tout seul la première fois que vous ouvrez le chat et sa section commence maintenant par quatre guides animés faits avec de vraies captures (contact unique, groupe, relais, SCPT Link Server).
- Le lecteur du guide affiche maintenant les images GIF animées.

## 0.9.122 - 2026-12-21

> Corrigé : blocage au démarrage sur Linux et macOS quand une mise à jour était disponible

### Fixed
- Le démarrage ne reste plus bloqué sur le chargeur (98-99 %) sous Linux et macOS quand une mise à jour de ScreepT ou d’un plugin est disponible, ou que le serveur de mises à jour est injoignable : la vérification au démarrage ne bloque plus le thread de la fenêtre.

## 0.9.121 - 2026-12-20

> Nouveautés : SCPT Link Server optionnel pour le chat (au choix pour chaque chat), une section confidentialité et des messages qui attendent les contacts hors ligne

### New
- Chat sécurisé, SCPT Link Server (optionnel) : pour chaque chat, vous choisissez entre « Direct uniquement (pair à pair) », par défaut, et « Aussi via le SCPT Link Server ». Le choix est expliqué clairement (quand cela marche, ce que voit le serveur, combien de temps les données restent) et une icône d’avertissement s’affiche quand le serveur est actif. Le serveur de ce site est déjà renseigné dans les réglages ; rien ne lui est envoyé tant qu’un chat ne l’utilise pas. Le serveur relaie des messages chiffrés et ne les lit jamais ; votre adresse réseau n’est conservée que scellée, lisible seulement par les personnes autorisées, et oubliée après environ 10 minutes.
- Chat sécurisé : un nom d’utilisateur optionnel (3 à 24 caractères, premier arrivé, premier servi) permet aux contacts autorisés de vous trouver via le serveur. Le nom est vérifié auprès du serveur dès l’enregistrement des réglages.
- Chat sécurisé : un message à un contact hors ligne attend sur ce PC, s’affiche estompé avec une bande orange et « Pas encore envoyé », et est conservé (chiffré) même si vous fermez ScreepT ; il part quand le contact est en ligne.
- Aide > Politique de confidentialité ouvre la politique du site, et le guide a une nouvelle section, « Confidentialité : ce qui quitte votre PC ».

### Improved
- Chat sécurisé : le titre de la fenêtre affiche votre nom public et la barre d’état signale quand un contact change le sien. Un nouveau nom est aussi mis à jour tout de suite sur le serveur.
- Chat sécurisé : les fichiers reçus comptent comme non lus, de même que les messages du chat ouvert quand la fenêtre est derrière les autres.
- Chat sécurisé : les conversations enregistrées sont écrites sur le disque toutes les 30 secondes, un plantage ne fait donc presque rien perdre.

## 0.9.120 - 2026-12-19

> Nouveau : nom et image dans le chat, notifications, suppression de messages, plusieurs plugins d'un coup

### New
- Chat sécurisé, Mon profil : choisissez le nom et l'image que voient vos contacts. L'image peut peser jusqu'à 1 Mo ; une plus grande est compressée en JPEG automatiquement et la version compressée est utilisée. Vos contacts se mettent à jour seuls, sauf si vous les avez renommés (laissez le nom vide dans Détails pour suivre à nouveau le leur).
- Chat sécurisé, notifications : quand la fenêtre n'est pas au premier plan, le bouton de la barre clignote et une petite fenêtre montre qui a écrit ; un point rouge sur l'icône signale les messages non lus. Désactivables dans Paramètres.
- Chat sécurisé : la case « Toujours au premier plan » garde la fenêtre au-dessus des autres.
- Chat sécurisé : vous pouvez supprimer vos messages, pour vous seul ou pour tous (pour les textes, et seulement si le contact est en ligne).
- Gestionnaire de plugins : une case sur chaque ligne et « Appliquer la sélection » installent, mettent à jour et retirent plusieurs plugins d'un coup. Chaque plugin est traité à part : un échec est signalé par un avertissement et les autres continuent. Les changements valent au prochain démarrage.

## 0.9.119 - 2026-12-19

> Nouveautés : chat de groupe, un chat qui s'explique tout seul et ressemble à ScreepT, un arrêt d'urgence, un démarrage plus rapide et plus solide

### New
- Chat sécurisé, groupes (bêta) : jusqu'à 8 personnes, de bout en bout, sans serveur intermédiaire. Le bouton « Groupes... » du chat crée un groupe, invite par texte ou code QR, et l'on rejoint via n'importe quel membre. Chaque modification du groupe (qui entre, qui sort, changements de clés) est un événement signé, donc chaque membre voit le même groupe. Celui qui entre peut demander les messages précédents : la moitié des membres doit l'accepter ; les demandes suivantes exigent jusqu'à 4 approbations. Celui qui décoche « Conserver ce chat » quitte le groupe et perd les messages, et revenir demande la moitié des membres. Un groupe peut utiliser un relais (Détails > relais) pour joindre des membres qui ne sont jamais en ligne en même temps : il ne garde que des événements signés, jamais de clés, mais c'est du TCP simple, donc il voit qui lui parle.
- Les signatures de groupe sont post-quantiques : ECDSA P-256 et ML-DSA-65 (FIPS 204) ensemble, les deux doivent être valides. ML-DSA est écrit à l'intérieur de ScreepT, sans nouvelle bibliothèque, et vérifié avec les vecteurs de test officiels du NIST ; personne d'autre ne l'a encore relu.
- Un bouton « ? » dans le chat ouvre la nouvelle section du guide « Chat sécurisé : fonctionnement du chiffrement et mode d'emploi », aussi dans le guide et le README.
- Arrêt d'urgence : maintenez Ctrl+Shift+Alt et appuyez quatre fois sur F4 en 3 secondes pour demander à ScreepT de se terminer. Un petit surveillant séparé affiche la question dans le style de l'application et arrête le processus si vous confirmez.

### Improved
- Le chat a son propre aspect, plus proche de la page d'accueil : cartes plates avec une bande latérale du côté de l'auteur, accent menthe, avatars en carrés arrondis, moins proche d'une messagerie.
- Les messages comme « il faut être en ligne pour recevoir des fichiers » apparaissent sous forme de bandeau coloré en bas (rouge pour les erreurs, ambre pour les avertissements, vert pour les réussites), qui disparaît tout seul ou avec sa croix, avec des couleurs mélangées au thème pour rester lisibles dans tous les styles.
- Pièces jointes : si le contact n'est pas en ligne, ScreepT le signale avant l'ouverture du sélecteur de fichiers, et non après que vous avez choisi un fichier.
- Contacts du chat : menu du clic droit avec Détails et Supprimer le contact, curseur en main sur les boutons et curseur texte dans les champs, et un contact qui change d'IP se reconnecte tout seul.
- L'outil choisi au démarrage (Éditeur de fichiers, etc.) se charge avant l'apparition de la page d'accueil ; les fenêtres ne s'affichent plus sans style pendant un instant à l'ouverture.
- Le démarrage sous Linux et Mac est plus solide : une vérification accessoire qui échoue ne bloque plus le lancement.
- LogSearch : les champs de date affichent le format avec heures, minutes et secondes, et le filtre en tient compte.
- Éditeur de fichiers : les onglets PDF ou images se rechargent quand le fichier change sur le disque, et l'éditeur est plus rapide avec beaucoup de fichiers ouverts.

### Fixed
- Le curseur « chargement » pouvait rester affiché après l'ouverture du Crypter.

## 0.9.118 - 2026-12-18

> Nouveautés : chat sécurisé de pair à pair (post-quantique), formes et vitesses d'animation dans Image Studio, un Crypter à six modes

### New
- Chat sécurisé (bêta), dans Various : deux personnes parlent directement, de bout en bout, sans serveur au milieu. Le premier contact est une invitation (texte ou code QR) avec un numéro de sécurité à comparer ; ensuite le contact est mémorisé et se reconnecte tout seul. La poignée de main associe X25519 et ML-KEM-768 (post-quantique). Les textes peuvent avoir du **gras**, de l'*italique* et du `code`, et un texte écrit pendant que l'autre est hors ligne part à son retour. Cela fonctionne sur le même réseau, en IPv6, avec UPnP, ou via un relais à vous (`scpt crypt relay`) et un proxy SOCKS5 facultatif. Les contacts sont gardés scellés sous votre clé dans le dossier des clés ; les conversations restent en mémoire seulement. Il n'a pas été relu par des tiers.
- CreepT > Keys... ouvre seule la fenêtre de votre paire de clés et des contacts, pas seulement depuis le Crypter.

### Improved
- Six modes au choix : Sécurisé AES-256, Sécurisé AES-128, Maximum, Ultra, Clés publiques et Personnalisé. L'image clé est désormais une option des modes à mot de passe (« Avec une image clé »), et les modes Legacy n'apparaissent que lorsqu'il y a un ancien fichier à ouvrir. Ils servent uniquement à ouvrir d'anciens fichiers et le disent quand on les choisit.
- Les fichiers chiffrés portent un key commitment : un fichier ne s'ouvre qu'avec une seule clé, et un mauvais mot de passe est refusé avant tout déchiffrement. Les fichiers chiffrés par cette version ne s'ouvrent pas dans la 0.9.117 ou antérieure ; ceux des versions précédentes continuent de s'ouvrir.
- Les dossiers chiffrés fichier par fichier, et les zips de fichiers chiffrés, retiennent les noms et le nombre de fichiers : les fichiers renommés ou échangés reviennent sous leur nom d'origine, les fichiers manquants ou étrangers sont signalés.
- Lors du chiffrement d'un dossier, un avertissement signale les liens qui mènent à l'extérieur : ce qu'ils désignent serait chiffré aussi.
- Les fichiers du programme qui ne sont pas les fichiers signés, ou sans signature, arrêtent ScreepT au démarrage et l'installation d'une mise à jour, sans « continuer quand même ». Les builds de l'auteur démarrent avec la variable d'environnement SCREEPT_DEV.
- Le mode Clés publiques est désormais post-quantique : les nouvelles paires de clés associent X25519 et ML-KEM-768 (le standard post-quantique du NIST, FIPS 203), puis AES-256-GCM et ChaCha20-Poly1305 comme avant. Où : Crypter, mode Clés publiques, bouton Keys... Les nouvelles clés sont hybrides d'office. Les clés faites par les versions précédentes affichent « Post-quantum protection: off » et un bouton Add post-quantum protection : il crée une nouvelle clé publique à donner à ceux qui vous envoient des fichiers ; les fichiers déjà reçus s'ouvrent toujours et une copie datée de l'ancien fichier de clés reste dans le même dossier. Un fichier n'est hybride que si tous ses destinataires ont une clé post-quantique (la fenêtre le dit avant de chiffrer). Les fichiers et clés avec la partie post-quantique ne s'ouvrent pas en 0.9.117 ou avant. Les modes avec mot de passe n'ont besoin de rien : ils n'utilisent que de la cryptographie symétrique.
- Image Studio, animations : chaque section peut avoir sa forme (cosinus, sinus, linéaire, paliers, hyperbole, racine, carré, dent de scie) et sa vitesse (de x 1/4 à x 4), avec un petit graphique de la façon dont l'effet évolue sur le cycle. En Psychédélie, la forme est la vitesse de rotation.
- Image Studio, exportation : à côté d'Exporter, une liste choisit Image ou Animation. La fenêtre d'animation montre une case par section, cochée là où quelque chose est réglé, avec la taille estimée du fichier. Le bouton Exporter l'animation disparaît : il n'est plus nécessaire d'avoir une animation active pour l'exporter.
- Image Studio, Psychédélie : l'ancien curseur Strength s'appelle maintenant Opacity, et un nouveau curseur Distortion réduit chaque distorsion (forme, courbure, torsion, vagues, zoom, décalage RVB) à partir de son maximum : à 10 %, elles ont un dixième de leur taille.
- Image Studio, aperçu : une liste Rapide / Équilibrée / Nette décide de la rapidité et de la finesse du premier coup d'œil. Avec de grandes images, chaque modification montre aussitôt un brouillon puis l'image complète ; la taille du fichier n'est estimée que lorsque l'image est prête.

### Fixed
- Un chiffrement interrompu pouvait laisser un fichier tronqué qui semblait chiffré. Le résultat ne reçoit désormais son nom qu'une fois complet.
- Les données cachées dans une image laissaient des traces visibles en comparant plusieurs images faites avec le même mot de passe. Les images faites avec les versions précédentes s'ouvrent toujours.
- Dans Image Studio, l'animation se figeait quand l'image était affichée en plein écran. Elle continue maintenant de bouger.

## 0.9.117 - 2026-12-16

> Corrections : notes de version après une mise à jour, plugins dans la vérification d'authenticité, le bouton Vault à sa place

### Improved
- Le bouton Vault est à côté du champ de mot de passe, près du générateur de mots de passe, dans le Crypter et dans le File Editor. Il n'est plus dans le générateur.
- Quand la liste des plugins est refusée parce qu'elle n'est pas signée, le message le dit.

### Fixed
- Les notes d'une nouvelle version ne s'affichaient pas après une mise à jour. Elles apparaissent maintenant une fois, après la recherche de mises à jour au démarrage.
- Les bibliothèques installées par les plugins faisaient apparaître l'application comme modifiée dans la vérification d'authenticité. Elles sont maintenant listées à part.

## 0.9.116 - 2026-12-16

> Nouveau : un coffre de mots de passe, une visionneuse office, un lecteur multimédia enrichi et des mises à jour signées

### New
- Coffre de mots de passe (Outils, Alt+Shift+V) : identifiants, mots de passe, notes et images clés dans un coffre chiffré ouvert avec une phrase maîtresse, avec export et import. Les champs de mot de passe ont un bouton pour les remplir depuis le coffre.
- Visionneuse office (Outils, Alt+Shift+F, ou en onglet de l'éditeur) : lecture de docx, odt, xlsx et ods, édition de csv et tsv. Retour à la ligne automatique pour les documents.
- Lecteur multimédia : file d'attente, répétition, vitesse, commandes en plein écran, volume avec la molette et export d'une section choisie avec un curseur de plage.
- Les mises à jour automatiques ne sont installées que si elles sont signées par l'auteur de ScreepT.
- Aide > Vérifier que cette copie est authentique : compare les fichiers du programme à la liste signée par l'auteur, pour repérer des fichiers modifiés ou corrompus.

### Improved
- Le générateur de mots de passe ouvert depuis le coffre, l'éditeur de fichiers ou le Crypter a un bouton Insérer qui remplit le champ.
- Crypter : les fichiers déchiffrés temporaires sont conservés dans votre dossier de données privé au lieu du Bureau, et sont écrasés avant d'être supprimés.
- Nouveaux raccourcis : Lecteur multimédia Alt+Shift+A, Convertisseur multimédia Alt+Shift+B, Espace disque Alt+Shift+G. Nouvelles icônes pour LogSearch, le coffre de mots de passe et Key Image Vault.

### Fixed
- Crypter : une opération sur plusieurs fichiers pouvait être signalée comme réussie alors que certains avaient échoué. Les fichiers en échec sont maintenant listés.
- L'import d'une image clé qui n'était pas un PNG ne fonctionnait pas.
- Les notes de version pouvaient réapparaître pour une version plus ancienne que la dernière vue.

## 0.9.115 - 2026-12-16

> Nouveau : une note de sécurité pour chaque mode du Crypter, les fichiers générés à portée de main et une vue de l'espace disque qui se met à jour seule

### New
- Crypter : chaque mode a une note de sécurité de 1 à 10 (couches de chiffrement, hachage du mot de passe, image clé, dissimulation dans une image). Les modes sont classés du plus fort au plus faible, un mot de passe faible abaisse la note et l'onglet Guide explique l'échelle.
- Crypter : nouvel onglet Fichiers générés avec les dossiers créés par Creept et DeCreept pendant la session. Clic droit pour ouvrir un fichier déchiffré dans ScreepT ou son dossier comme espace de travail, ou pour ouvrir déchiffré dans l'éditeur de fichiers un .scpt protégé par mot de passe (l'enregistrement le chiffre à nouveau). Les fichiers se glissent de là vers les deux listes.
- Espace disque : les fichiers et dossiers créés ou supprimés sont détectés tant que la fenêtre est ouverte, et une barre en haut montre l'espace utilisé et libre de chaque disque.
- Un bouton à côté du champ du mot de passe, dans le Crypter et dans l'éditeur de fichiers, ouvre le générateur de mots de passe.

### Improved
- Crypter : listes séparées pour les fichiers à chiffrer (à gauche) et à déchiffrer (à droite) ; guide, sortie, dictionnaire d'images, aperçu et log sont des onglets au centre.
- Crypter : à la fin d'une opération, les résultats s'affichent dans ScreepT, sans ouvrir le gestionnaire de fichiers. Creept retient le dernier dossier de destination, DeCreept jamais. Plus de message à chaque fichier ajouté.
- Espace disque : progression de l'analyse et pourcentages des dossiers plus clairs.

### Fixed
- L'ouverture d'une boîte de dialogue de fichiers pouvait laisser le thème sombre appliqué à moitié.
- Modifier dans l'éditeur de fichiers un fichier chiffré avec des fins de ligne Windows pouvait couper ses lignes à l'enregistrement.

## 0.9.114 - 2026-12-16

> Amélioré : question compacte avant d'installer une mise à jour

### Improved
- La question demandant s'il faut sauvegarder l'installation actuelle avant une mise à jour est désormais compacte et sur plusieurs lignes, au lieu d'une ligne aussi large que l'écran.

## 0.9.113 - 2026-12-15

> Corrigé : les mises à jour et les téléchargements de plugins ne restent plus bloqués à 100 %

### Improved
- Les fenêtres de téléchargement montrent la progression réelle : texte « Downloading... » et barre qui suit les octets reçus, jamais à 100 % avant la fin du fichier.
- Les connexions au serveur de mises à jour abandonnent après 30 secondes au lieu d'attendre indéfiniment (VPN, proxy).

### Fixed
- En mettant à jour ScreepT ou un plugin, on restait parfois bloqué à 100 % jusqu'à la fermeture manuelle de la fenêtre de progression.
- Un téléchargement échoué ou interrompu est signalé comme une erreur et le fichier partiel est supprimé, au lieu de sembler terminé.
- Installation d'un plugin dont la somme de contrôle ne peut pas être vérifiée : « Non » annule désormais l'installation et « Oui » l'effectue (c'était l'inverse).
- Un fichier de plugin tout juste vérifié pouvait rester verrouillé sous Windows et ne pas être remplacé par une mise à jour.
- Les messages « serveur injoignable » et « mises à jour indisponibles » s'affichent de nouveau lors du téléchargement d'une mise à jour.

## 0.9.112 - 2026-12-13

> Nouveau : animez vos images et exportez-les en GIF ou en vidéo

### New
- Image Studio : Animer dans Recadrage, Réglages, Effets, Filtres, Psychédélisme, Rotation et miroir, Bordure et texte, avec aperçu en direct.
- Image Studio : Exporter l'animation enregistre un GIF, ou une vidéo (MP4, MKV, MOV, WebM, AVI) avec le plugin Formats multimédias et FFmpeg. Choisissez les animations, la durée, les images par seconde et la taille, avec le poids estimé.
- Image Studio : élargissez le panneau latéral en le faisant glisser, repliez-le en une bande fine et rouvrez-le.

### Improved
- En enregistrant ou exportant sur un fichier existant : écraser, nouveau nom numéroté ou annuler.
- Les avertissements d'un plugin sont affichés avant son téléchargement ou sa mise à jour.

### Fixed
- Lecteur multimédia : les grandes vidéos ne restent plus sur une image fixe pendant que le son joue (mettez le plugin Formats multimédias à jour en 1.0.1).
- Image Studio : les listes et les champs ne sont plus coupés dans le panneau latéral.
- Image Studio : exporter et enregistrer ne répondent plus « fichier introuvable » pour un nouveau nom.
- Mode sombre : les textes ne deviennent plus sombres après l'ouverture d'une vue HTML.

## 0.9.111 - 2026-12-13

> Nouveau : un lecteur et un convertisseur multimédia par lots

### New
- Lecteur multimédia (Outils > Lecteur multimédia, ou dans un onglet de l'éditeur de fichiers) : lecture, pause, avance, volume, plein écran, glisser-déposer.
- Convertisseur multimédia : un ou plusieurs fichiers vers un autre format, avec progression et annulation ; les originaux ne sont jamais écrasés.
- Intégrés : les formats connus de Java (WAV, AIFF, AU, MIDI, GIF animé et images courantes).
- MP4, MKV, WebM, AVI, MOV, MP3, FLAC et d'autres arrivent avec le plugin Formats multimédias (FFmpeg), publié séparément.

## 0.9.110 - 2026-12-13

> Psychédélie et annuler/rétablir dans Image Studio, une barre d’outils qui suit l’onglet actif et l’OCR à nouveau fonctionnel

### New
- Image Studio : section Psychédélie (modes Classic et Nerd) : kaléidoscope, mandala infini, tunnel, vortex, liquide, bulles de verre et plis fractals, avec réglages en direct, Animer et Surprends-moi.
- Image Studio : annuler et rétablir les modifications (Ctrl+Z, Ctrl+Y ou Ctrl+Shift+Z, et deux boutons).

### Improved
- Éditeur : la barre d’outils suit l’onglet actif : les onglets de visionneuse ne gardent que les fonctions utiles, et Image vers texte et PDF vers texte partent du fichier affiché.
- Image Studio : filtres plus rapides.

### Fixed
- Image vers texte et PDF vers texte (OCR) ne fonctionnaient pas.
- Menu Plugins : il est rempli avant de s’ouvrir.
- Les onglets de visionneuse n’affichent plus la bande des numéros de ligne.

## 0.9.109 - 2026-12-13

> Rechercher et remplacer en un seul outil avec les résultats en un coup d’œil sur la carte et un historique en onglets, un CreepT mieux rangé, un LogSearch enrichi et les tailles des dossiers seules

### New
- Utilisation du disque : « Tailles des dossiers seules », uniquement l’arbre avec la taille de chaque dossier et sous-dossier.
- Utilisation du disque : un dossier qui en contient de déjà analysés réutilise leurs tailles ; un dossier déjà inclus est montré dans l’arbre.
- Éditeur : Rechercher et remplacer dans le fichier actuel, en un seul outil : chaque occurrence est surlignée dans la carte du document, qui s’ouvre toute seule. Les lignes avec une occurrence sont colorées dans la carte, et les repères à côté montrent où elles sont dans tout le fichier : un clic y mène.
- Éditeur : « Afficher les résultats dans le panneau » liste les occurrences du document actuel ou de tous les documents ouverts, groupées par fichier sous l’éditeur ; un clic y mène. Remplace la fenêtre Tout rechercher.
- LogSearch : sélection libre du texte à la souris (partie d’une ligne ou plusieurs lignes, double clic pour le mot), par-dessus les lignes surlignées ; Ctrl+C copie le texte sélectionné.
- LogSearch : clic droit sur la sélection pour la rechercher, exclure les lignes qui la contiennent ou lui donner une étiquette de couleur (6 couleurs, dans les deux vues).
- LogSearch : copie des lignes avec leurs numéros.
- LogSearch : recherches récentes avec la flèche bas ou un clic sur la loupe.
- Éditeur : chaque recherche affichée dans le panneau de résultats reste sous forme d’onglet : épinglez-le, renommez-le ou fermez-le pour garder plusieurs résultats sous la main. L’historique dure tant que ScreepT est ouvert : ses fichiers temporaires sont supprimés à la fermeture et les résultats de documents déchiffrés ne sont jamais écrits sur le disque.

### Improved
- Mise à jour des bibliothèques tierces présentant des failles de sécurité connues (jsoup, Rhino).
- CreepT : panneau plus clair et plus compact : sections titrées, Creept à gauche et DeCreept à droite avec ce qui manque à chacun, panneaux latéraux en encadrés, couleurs qui suivent le thème choisi.
- Éditeur : la carte du document ouverte par une recherche se ferme avec la fenêtre de recherche ou le panneau de résultats ; une carte que vous avez ouverte reste.

## 0.9.108 - 2026-12-11

> Utilisation du disque montre en quelques secondes ce qui remplit vos disques, ScreepT parle votre langue et l'éditeur s'adapte à toute largeur de fenêtre

### New
- Utilisation du disque (Outils > Utilisation du disque) : les fichiers les plus lourds des dossiers ou disques choisis pendant l'analyse, l'espace par type de fichier, les dossiers par taille, la recherche par nom et la suppression définitive des fichiers sélectionnés. Les dossiers s'ajoutent aussi par glisser-déposer.
- Vitesses d'Utilisation du disque : Base, Équilibrée, Rapide et Ultra. Avec les droits administrateur, Ultra lit des disques NTFS entiers directement depuis la MFT : un C: complet en 6 secondes environ, même à froid. Vitesse d'analyse actuelle, dernière, moyenne et record, en fichiers/s ou octets/s.
- Cacher dans une image : les données trop grandes pour l'image peuvent être réparties, après confirmation, sur plusieurs copies de celle-ci (toutes sont nécessaires pour les récupérer).
- Sélecteur de langue dans le launcher : il s'ouvre dans la langue choisie dans ScreepT et le choix vaut pour les deux.
- La licence et les conditions d'utilisation sont affichées dans la langue choisie (le texte anglais prévaut), avec le choix de la langue sur la fenêtre d'acceptation.
- Notes de version dans la langue choisie, depuis la version 0.9.98.
- Barre de l'arborescence : menus espace de travail, tri et affichage, verrouillage et filtre. Par défaut les fichiers les plus récents sont en tête.
- Ctrl +, Ctrl - et Ctrl 0 modifient le zoom de l'éditeur.

### Improved
- Le File Editor s'adapte à la largeur de la fenêtre : les barres passent à la ligne au lieu d'être coupées.
- Dans les fenêtres étroites, les détails de mémoire et de Java de la barre de menus se masquent et reviennent dès qu'ils tiennent.
- Beaucoup d'autres textes de l'interface et du launcher sont traduits.
- La taille de l'interface est Small par défaut, aussi pour ceux qui étaient encore sur Medium. Mini, Big, XXL et Custom sont conservés.
- "Remove spaces" passe à Ctrl+Alt+-.

### Fixed
- Les textes chinois n'affichent plus de barre oblique inverse en trop.
- Options du launcher : les boutons ne se chevauchent plus dans les langues plus longues.
- Arborescence : les dossiers ouverts et la sélection sont correctement restaurés.
- Plus de marque sur les fichiers sans saut de ligne final, ni sur la ligne du BOM.

## 0.9.107 - 2026-12-10
> L'aide là où vous êtes : un "?" qui ouvre juste la bonne page du guide, un how-to pour chaque commande scpt et des clés publiques plus claires

### New
- Un "?" bleu à côté de l'épingle (ou F1) ouvre la partie du guide consacrée à la page où vous êtes ; les fenêtres d'outils ont le leur. Esc le ferme.
- How-to de la ligne de commande : une page pour chaque commande scpt, avec des options et des exemples à copier ; depuis Help > Command line (scpt) ou le "?" du Shell.
- Clés publiques : "Restaurer depuis la sauvegarde..." remet en place une clé privée sauvegardée, "Ouvrir dans l'explorateur" affiche son dossier, et un encadré explique comment la garder en sécurité.

### Improved
- CreepT : choisissez d'abord le mode, puis seul le nécessaire apparaît : "Keys..." avec Public keys, pas de mot de passe pour la key image seule, "Key password" pour ouvrir les fichiers qui vous ont été envoyés.
- La fenêtre Keys se déroule en trois étapes et indique qui pourra ouvrir le prochain fichier ; plusieurs personnes peuvent être cochées.
- Champ mot de passe de CreepT lisible avec le thème sombre et le thème clair ; la ligne de robustesse parle comme le Password Generator, Mr. Robot compris.
- Traduction italienne du Password Generator, du Hash Checker, des lignes d'état de CreepT et des messages de Keys.
- Key Image Generator : types d'image lisibles, textes plus clairs. Image Studio : "Before" devient "Original". Les boutons de la ligne de commande disent ce qu'ils modifient dans le PATH.

### Fixed
- En-tête du Shell : "Interactif" ne chevauche plus la liste, et en mode interactif les boutons restent groupés à gauche.
- Search in files : ses libellés suivent la langue de ScreepT, et non celle de Java.
- Textes coupés dans Image Studio, dans le Hash Checker et sur les boutons de CreepT.
- scpt hash -c lit les fichiers de sommes de contrôle enregistrés par PowerShell (UTF-16) ; l'exemple de scpt log --help a ses arguments dans le bon ordre.

## 0.9.106 - 2026-12-08
> L'éditeur grandit : curseurs multiples, macros nommées, impression, vos propres langages, signets et raccourcis modifiables

### New
- Curseurs multiples : Ctrl+Shift+click ajoute un curseur ; la saisie, le collage, Backspace, Delete, Enter et les flèches agissent sur tous, Esc revient à un seul. Alt+N sélectionne l'occurrence suivante du mot sélectionné, pour écrire sur toutes à la fois (un seul Ctrl+Z annule).
- Macros nommées : Ctrl+F9 enregistre, F9 rejoue la dernière ; Text > Macros... les sauvegarde avec un nom, en rejoue une N fois (un seul Ctrl+Z annule), lui attribue une touche ou la supprime.
- Text > Insert numbers... : 1, 2, 3... (premier nombre, pas, lignes par nombre, base 10/16/8/2, zéros en tête) sur une sélection en colonne (Alt+glisser), sur les curseurs ou sur les lignes sélectionnées.
- Impression : Ctrl+P (ou Text > Print...) imprime sur une imprimante ou en PDF, noir sur blanc avec les couleurs du langage, même avec le thème sombre.
- Langages utilisateur : Text > User languages... définit votre propre langage (extensions, deux groupes de mots-clés, commentaires de ligne et de bloc, chaînes) ; les fichiers avec ces extensions s'ouvrent avec lui, Apply to this tab l'applique au texte courant.
- Signets : un clic dans la marge ou Ctrl+F2 marque une ligne d'un drapeau bleu, F2 / Shift+F2 vont au suivant / précédent.
- Tout rechercher : la fenêtre Find liste chaque correspondance avec sa ligne ; un double-clic ou Enter y mène. Aller au symbole : Ctrl+Shift+O liste les fonctions, classes et titres du fichier.
- Text > Keyboard shortcuts... : changez les touches des actions de l'éditeur ; elles sont conservées après un redémarrage.

### Fixed
- Types de fichiers : .asm s'ouvrait comme assembleur 6502, .json comme JSON avec commentaires et .yml comme Dockerfile ; désormais 6502 correspond à .a65, JSON avec commentaires à .jsonc et Dockerfile à .dockerfile (ou au fichier nommé Dockerfile)
- Ctrl+Del (effacer le texte) supprimait aussi le reste de la ligne dans l'éditeur
- Copier-coller : quand un autre programme occupait le presse-papiers, la copie pouvait échouer avec une erreur ; elle réessaie désormais pendant un instant

## 0.9.105 - 2026-12-07
> Une ligne de commande pour ScreepT : scpt <tool> cherche dans les fichiers et les logs, chiffre, retouche les images et crée des mots de passe depuis n'importe quel terminal ; le lancement à l'ouverture de session fonctionne désormais sous Linux et macOS

### New
- Ligne de commande : scpt <tool> [options] exécute les outils de ScreepT depuis n'importe quel terminal, sans ouvrir la fenêtre. scpt --help liste les outils, scpt <tool> --help en explique un. Outils disponibles à ce jour : scpt search (recherche dans les fichiers, le moteur de Search in files), scpt log (recherche dans un fichier log énorme par mots, niveau et jours, le moteur de LogSearch), scpt pass (mots de passe aléatoires et robustesse des mots de passe), scpt crypt (chiffrer et déchiffrer avec le moteur du Crypter : mot de passe saisi à une invite masquée, jamais dans la commande ; clés publiques, key image, dissimulation dans une image), scpt image (retoucher, convertir et nettoyer des images avec le moteur d'Image Studio : redimensionnement, filtres, suppression des métadonnées sans perte de qualité), scpt hash (md5, sha1, sha256, sha512 au format de sha256sum, avec vérification), scpt text (conversions de casse et d'identifiants, base64), scpt path. Guide : 2.18.
- Ajoutez scpt au PATH depuis le shell : le nouveau bouton console dans l'en-tête de la fenêtre du shell (et du panneau shell) ouvre la fenêtre Command line avec Add to PATH, Update PATH, Remove from PATH et le guide. De même depuis un terminal : scpt path add|remove|status. Windows : PATH utilisateur (sans droits d'administrateur) ; Linux et macOS : ~/.local/bin/scpt. Les terminaux de ScreepT disposent déjà de scpt.

### Improved
- screept-search devient scpt search (les lanceurs screept-search.bat et screept-search.sh sont remplacés par bin/scpt.bat et bin/scpt).

### Fixed
- Lancement à l'ouverture de session sous Linux et macOS : ScreepT démarre désormais via son propre ScreepT.sh avec une entrée de votre utilisateur (dossier autostart ou LaunchAgent), sans droits d'administrateur ; auparavant il tentait d'écrire dans /etc/init.d, ce qui ne fait rien sur un poste de bureau
- Compression d'un dossier en zip (outils de mise à jour, publication) : un dossier vide laissait le fichier zip verrouillé sous Windows, et la fenêtre de progression pouvait parfois bloquer l'outil

## 0.9.104 - 2026-12-06
> Les modèles à portée de main : Ctrl+T ouvre un panneau avec recherche au niveau du curseur, Ctrl+Shift+T enregistre la sélection comme modèle

### New
- Panneau Templates : [Ctrl + T], le bouton Templates ou clic droit > Insert template ouvre un panneau au niveau du curseur. Tapez pour filtrer (nom, initiales ou texte), les flèches pour vous déplacer, Enter ou un clic pour insérer. Un aperçu montre le modèle, les plus récemment utilisés viennent en premier.
- [Ctrl + Shift + T] ou clic droit > Save selection as template : saisissez un nom, appuyez sur Enter. Renommez (F2), supprimez, modifiez dans un onglet, importez un fichier et ouvrez le dossier depuis le même panneau, sans boîtes de dialogue.
- Variables de modèle : ${cursor} place le curseur, ${selection} entoure le texte sélectionné, ainsi que ${clipboard}, ${date}, ${time}, ${datetime}, ${file} et ${user}. Les lignes insérées conservent l'indentation de la ligne.
- Mots raccourcis : tapez par exemple "html", appuyez sur [Ctrl + T] et Enter remplace le mot par le modèle correspondant.

### Improved
- L'ancienne fenêtre de gestion des Templates est remplacée par le nouveau panneau.
- Le guide italien est à jour par rapport au guide anglais.
- Journalisation plus rapide et mécanismes internes allégés : code inutilisé retiré des bibliothèques communes, traduction de l'interface découpée en parties plus petites et entièrement testées.

### Fixed
- Gestion de Esc dans les petites fenêtres popup : le relâchement de n'importe quelle touche les fermait, désormais seul Esc le fait.
- La popup d'aperçu CRLF de l'éditeur pouvait se fermer toute seule en déplaçant la souris, et laissait des listeners derrière elle à chaque ouverture.
- Dupliquer la dernière ligne d'un fichier produisait "abcabc" ; dupliquer vers le haut plusieurs lignes sélectionnées les insérait à l'intérieur de la sélection.
- Les icônes transparentes devenaient noires dans certaines boîtes de dialogue.
- Le déplacement de la fenêtre de progression de la mise à jour ignorait le second écran.
- Surveillance de fichiers : nouveaux fichiers signalés plusieurs fois, suppressions dans le dossier du Key Image Vault ignorées, plantage quand le dossier surveillé est absent.
- La recherche par nom de fichier s'arrêtait sur les dossiers illisibles ; les fichiers de paramètres commentés perdaient à l'enregistrement les clés nouvellement ajoutées.
- Informations matérielles : mémoire GPU avec décimales mal affichée ; systèmes x86_64 détectés comme 32 bits.
- Fichier log de l'updater autonome écrit avec le jeu de caractères du système au lieu d'UTF-8 ; messages perdus quand le logger échouait.
- Aide des options : en passant d'une option dont la fiche était ouverte à une autre, la nouvelle fiche pouvait rester fermée.
- Propriétés du fichier : le hash de certains fichiers était tronqué, les images énormes provoquaient un dépassement sur la taille, les dates futures affichaient "now".
- Boîte de dialogue Find : la case "Mark All" ne montrait pas le véritable état initial.
- Couleurs de syntaxe : le gras/italique choisi pour un style sans police propre était perdu sans avertissement.
- Sélection en colonne (rectangulaire) : le remplacement d'une sélection ordinaire supprimait le mauvais texte, et une sélection vide provoquait une erreur.
- Gestionnaire de plugins : fermer la fenêtre pendant l'installation d'un plugin la fermait quand même (la question arrivait après) ; la colonne "Description" était intitulée "DeScreepTion" ; l'en-tête du tableau pouvait échouer quand la liste était reconstruite sur le même tableau.

## 0.9.103 - 2026-12-05
> Alt+F4 trois fois ferme ScreepT même quand il est bloqué, la fenêtre principale n'apparaît que lorsqu'elle est prête, et les marques de lignes modifiées sont exactes sur les fichiers Windows

### New
- Fermeture d'urgence : [Alt + F4] trois fois de suite ferme ScreepT même quand il ne répond plus (également sur la fenêtre "Ne répond pas" de Windows) : les fichiers temporaires déchiffrés sont d'abord supprimés. Quand ScreepT répond, la question de fermeture habituelle s'affiche.
- Une façon cachée d'écouter un tout nouveau thème de démarrage sur la page d'accueil (voir la liste des easter eggs).

### Improved
- Démarrage : la fenêtre principale n'apparaît agrandie que lorsqu'elle est prête, avec un court fondu d'entrée, au lieu d'une fenêtre petite ou blanche pendant le chargement.
- Marques de lignes modifiées : après un enregistrement, les marques des changements enregistrés restent visibles, estompées, jusqu'à la modification suivante.
- Plus de 140 messages des boîtes de dialogue (Image Studio, Quick Notes, gestionnaire de plugins, arborescences de fichiers, moniteur de fichiers, configuration et plus) sont désormais traduits dans toutes les langues.
- Fenêtre principale, menu et démarrage découpés en parties plus petites avec leurs propres tests : mêmes fonctions, moins de dépendances cachées.

### Fixed
- File editor : sur les fichiers avec des fins de ligne Windows, une espace saisie à la fin d'une ligne marquait la ligne suivante comme nouvelle et pouvait ajouter une ligne vide à l'enregistrement.
- Marques de lignes modifiées : un changement entre deux lignes identiques était affiché comme une nouvelle ligne, décalée d'une ligne.
- Recherche de fichiers : dans le nom de fichier, seuls * et ? sont désormais des jokers ; les points, crochets et autres symboles sont recherchés tels quels.
- "Replace spaces with tabs" n'ajoute plus de ligne à la fin du texte.
- Sélecteur de couleur : le champ HSB décalait légèrement la couleur (valeurs arrondies, et virgule décimale avec certaines langues).
- La partie droite du titre de la fenêtre accumulait des espaces en trop et échouait avec les titres courts.

## 0.9.102 - 2026-12-05
> Le file editor montre à côté des numéros de ligne ce qui a changé depuis le dernier enregistrement, compare le texte avec le fichier enregistré dans JMeld et formate le code dans tous les langages courants avec une seule touche

### New
- File editor : la colonne des numéros de ligne marque les lignes changées depuis le dernier enregistrement : bleu pour les lignes modifiées, vert pour les nouvelles, une marque rouge là où des lignes ont été supprimées. Cela fonctionne sur chaque onglet de texte (pas sur les fichiers chiffrés, les visionneuses, le mode tail ni les fichiers de plus de 8 MB) et s'exécute en arrière-plan.
- File editor : "Compare with saved file" dans le menu du clic droit et dans la barre d'outils ouvre JMeld avec le fichier sur le disque et le texte de l'onglet (affiché quand le plugin Code Comparator est installé).
- File editor : le bouton Format de la barre d'outils et Ctrl+Shift+F formatent les lignes sélectionnées, ou tout le texte, avec une seule annulation : JSON, XML et HTML, SQL et PL/SQL, Java, JavaScript, C, C#, CSS et les autres langages à accolades, Lua, Bash, Batch, Visual Basic et Delphi ; Python, YAML et Markdown bénéficient d'un nettoyage des espaces et des lignes vides.
- Un court son de démarrage, généré à nouveau à chaque lancement (General Options > Startup sound, volume selon le volume général). Tous les autres sons de l'application ont été supprimés.

### Improved
- Fenêtre principale, démarrage et file editor réécrits en parties plus petites et documentées : mêmes fonctions, moins de threads (un thread d'enregistrement automatique au lieu de deux) et des entrées de menu qui ne restent jamais bloquées après une erreur.
- Boîtes de dialogue : les corrections de Esc et du focus sont désormais actives dans toutes les boîtes de dialogue de ScreepT ; les messages d'information n'affichent plus d'icône d'erreur.
- Crypter : un dossier entier est signalé en échec dès que l'un de ses fichiers échoue (auparavant, seul le dernier fichier comptait) ; la raison précise d'une erreur est conservée et affichée.
- Puppynoid : les sons ne sont plus en retard sur le jeu, et le réglage du son ne change plus tout seul à chaque nouveau niveau.

### Fixed
- File editor : "Tout fermer" après un "Annuler" ne fermait plus ; avec deux panneaux, la question d'enregistrement pouvait enregistrer l'onglet au premier plan et fermer celui qui était modifié, en perdant ses changements.
- File editor : une ouverture échouée pouvait associer le fichier à l'onglet au premier plan, de sorte qu'un enregistrement ultérieur écrasait le mauvais fichier ; l'icône du fichier n'apparaissait jamais sur le premier onglet ; l'œil du mode tail était copié sur chaque onglet.
- File editor : "Enregistrer sous" avec écrasement refusé affichait une erreur au lieu d'annuler ; la préférence de syntaxe était enregistrée avec la valeur précédente.
- Configuration : "Save current configuration as default", une fois annulé, déplaçait quand même la configuration vers le fichier par défaut ; le rechargement et la réinitialisation de la configuration continuaient après une erreur de lecture ; l'intervalle d'enregistrement automatique par défaut était de 5 millisecondes au lieu de 5 minutes ; un fichier de configuration aux fins de ligne cassées ne pouvait pas être chargé.
- Crypter : les noms des fichiers sans extension recevaient un point final, et les dossiers avec un point dans leur chemin obtenaient des noms erronés ; l'AES legacy acceptait un mot de passe vide et chiffrait avec une clé fixe : un mot de passe vide est désormais refusé au chiffrement (les anciens fichiers s'ouvrent toujours).

## 0.9.101 - 2026-12-05
> LogSearch est jusqu'à 15 fois plus rapide, avec un nouveau moteur d'expressions régulières et un choix Speed de Base à Ultra : 2 à 6 fois plus rapide que klogg sur chaque recherche que nous avons mesurée

### New
- LogSearch : liste Speed dans l'en-tête (Base, Balanced, Fast, Ultra) pour choisir quelle part du PC une recherche utilise ; Ultra utilise tous les threads, jusqu'à 128, pour les très gros processeurs.
- Search in files : en mode Terminal, la fenêtre a le bouton d'agrandissement dans sa barre de titre, et le terminal remplit l'écran.

### Improved
- Moteur de LogSearch : le texte est cherché sur tout le bloc lu, 8 octets à la fois, et seules les lignes qui le contiennent sont vérifiées ; les expressions régulières sans partie fixe tournent sur un nouveau moteur qui lit chaque octet une seule fois, et les alternatives comme ERROR|WARN cherchent chaque mot. Mesuré sur un log de 2 GB : 4 à 5 GB/s pour le texte (1,6 à 2,3 fois plus rapide qu'avant), 2 à 5 GB/s pour les expressions régulières (jusqu'à 15 fois plus rapide), 2 à 6 fois plus rapide que klogg ; les résultats sont les mêmes qu'avant.
- LogSearch : les threads sont réutilisés d'une recherche à l'autre et les tampons de lecture sont limités à un huitième de la mémoire, pour que les très gros processeurs ne manquent pas de mémoire.

### Fixed
- ScreepT se figeait quand Search files by name (ou un fichier ouvert depuis une recherche) démarrait alors que le file editor n'était pas encore chargé.

## 0.9.100 - 2026-12-04
> Search in files est plus rapide que ripgrep sur de nombreux fichiers et sur les fichiers énormes, avec un mode terminal dans la fenêtre, la progression et Stop partout et des statistiques de vitesse

### New
- Search in files : "Results in: Window | Terminal". Terminal ouvre le shell interactif de ScreepT dans la fenêtre (elle s'agrandit, et rétrécit de nouveau avec Window) et y lance la recherche avec screept-search ; le shell reste ouvert pour les recherches suivantes (la flèche haut permet de modifier la dernière, Help affiche toutes les options).
- Search in files : barre de progression et Stop aussi dans le terminal ; sur une console, screept-search affiche une ligne de progression en bas, et Ctrl+C imprime ce qui a été trouvé et le pourcentage atteint.
- Search in files : statistiques de vitesse comme dans LogSearch (moyenne, médiane, meilleure, pire, par type, recherches du terminal comprises) avec un rapport HTML à partager.
- Calculator : mode Compound Interest (Mode > Accessories) avec quatre niveaux, graphique, tableau année par année et sensibilité.

### Improved
- Moteur de Search in files : un gros fichier est découpé en parties explorées par tous les threads à la fois, balayage et comptage des lignes plus rapides, les expressions régulières ne s'exécutent que sur les lignes qui contiennent leur partie fixe. Mesuré sur 2 GB : un seul fichier énorme 1,4 fois plus rapide que ripgrep en ligne de commande ; 120 000 petits fichiers 1,9 fois plus rapide.
- Search in files : la progression suit les données lues (fluide même à l'intérieur d'un gros fichier) ; une recherche arrêtée indique où elle s'est arrêtée ("Interrupted at 47% with ...").
- screept-search : aide avec sections et exemples, --args-file, --no-progress, couleurs uniquement sur une vraie console, démarrage plus rapide.

### Fixed
- screept-search : les fichiers énormes avec énormément de lignes correspondantes pouvaient manquer de mémoire et être laissés de côté sans aucune erreur ; désormais les résultats sortent par morceaux et chaque problème est signalé (exit code 2).
- Les statistiques de vitesse s'ouvraient derrière la fenêtre de Search in files.
- Search files by name échouait quand le file editor n'était pas encore chargé.
- Calculator : conversions de base et d'unités avec de grands nombres, décimales avec une virgule, texte sombre sur le thème sombre.

## 0.9.99 - 2026-11-28
> ScreepT est open source (Apache License 2.0), et Search in files s'exécute en ligne de commande à pleine vitesse

### New
- ScreepT est open source sous Apache License 2.0 : vous pouvez l'utiliser, l'étudier, le modifier et le partager. Les textes sont dans LICENSE.txt et NOTICE.txt dans le dossier de ScreepT ; le nom et le logo restent à l'auteur.
- Conditions d'utilisation : au premier démarrage de cette version, vous acceptez la nouvelle "License and Terms of Use" (Help > License les affiche de nouveau).
- Search in files en ligne de commande : screept-search.bat (Linux et macOS : screept-search.sh) dans le dossier de ScreepT cherche avec tous les cœurs et sans limite de résultats, en affichant file:line:column:text ; -i, -w, -e (expression régulière), -g (filtre de fichiers), -c, -l, --sort et --stats, voir --help.
- Search in files : Run in terminal lance la même recherche en ligne de commande dans un terminal de ScreepT, avec les couleurs et les totaux à la fin ; Enter la relance.

### Improved
- Le terminal peut exécuter un programme à la place du shell, avec sa sortie en direct et ses couleurs.

## 0.9.98 - 2026-11-27
> Crypter : clés publiques, dissimulation dans une image, mode Ultra et Argon2id partout

### New
- Crypter : mode "Ultra". Le mot de passe devient la clé avec Argon2id (256 MB de mémoire, le standard moderne) et les données sont protégées par deux algorithmes de chiffrement de familles différentes, AES-256-GCM et ChaCha20-Poly1305, chacun avec sa propre clé.
- Crypter : couche ChaCha20-Poly1305 et dérivation de clé Argon2id dans Options... (Custom).
- Crypter : mode "Clés publiques" pour partager des fichiers sans partager de mot de passe. Keys... crée votre paire de clés (la clé privée est conservée dans un fichier protégé par votre mot de passe) et garde les clés publiques des personnes à qui vous envoyez des fichiers ; chacune d'elles ouvre le fichier avec son propre mot de passe.
- Crypter : cachez les données chiffrées dans une image ("Cacher dans une image" et "Picture..." sous les commandes, mémorisé). Le résultat est un PNG d'apparence normale ; sans le mot de passe, personne ne peut trouver les données. Au déchiffrement, le PNG est reconnu automatiquement.
- File editor : le chiffrement de texte utilise le moteur authentifié (Argon2id + AES-256-GCM) : le mot de passe compte en entier, les mots de passe erronés et les modifications sont détectés, les sauts de ligne sont conservés, et le bloc chiffré peut être collé n'importe où. Les textes chiffrés par les anciennes versions sont toujours déchiffrés.

### Improved
- Crypter : deux lignes sous les commandes indiquent ce dont Crypt et Decrypt ont besoin en ce moment (fichiers, mot de passe, key image, image, clés), avec ce qui manque encore ; pour le déchiffrement, elles lisent les fichiers sélectionnés et indiquent ainsi quel fichier a besoin de la key image ou de votre clé privée.
- Crypter : les modes Legacy ne font plus que déchiffrer les anciens fichiers (le chiffrement avec eux est refusé, avec la raison).
- Crypter : les modes Secure utilisent Argon2id (64 MB) au lieu de PBKDF2 : beaucoup plus difficile à attaquer, et les fichiers s'ouvrent plus vite. Les fichiers plus anciens s'ouvrent comme avant.
- Crypter : les mots de passe et les clés sont effacés de la mémoire bien plus soigneusement (SHA-2/HMAC/PBKDF2 maison avec des tampons effaçables, plus de copies du mot de passe laissées par les champs de mot de passe).
- Password generator : propose 20 caractères ; seuls les modes Legacy sont limités à 16.

### Fixed
- Crypter : "Zip of encrypted files" conserve désormais les dossiers vides.
- Crypter : une archive de dossier endommagée (.dir.scpt) affiche la véritable erreur et ne laisse jamais de fichiers derrière elle.
- Crypter : sur une nouvelle installation (sans dossier de dictionnaire de key image pour l'instant), une erreur était écrite dans le log chaque seconde.
