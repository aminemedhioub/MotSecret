Motsecret est un jeu multi-joueurs en Java où chaque joueur tente de deviner un mot secret en proposant des lettres ou des mots, 
tout en disposant d’un chat en temps réel et de notifications lorsqu’un joueur gagne.
Le projet combine trois technologies réseau : RMI, UDP et JMS. RMI gère toute la logique du jeu, notamment l’inscription des joueurs, les propositions, 
les scores et l’état individuel du mot, grâce à la sérialisation automatique des objets comme ResultatProposition.
UDP est utilisé pour le chat car il est très rapide et permet de diffuser efficacement les messages entre tous les joueurs.
JMS, via ActiveMQ, envoie les notifications de victoire, garantissant que tous les clients connectés reçoivent l’information instantanément.
L’architecture est divisée en deux parties :
Côté serveur, MainServeur lance les services RMI, UDP et JMS, ServeurRMI contient toute la logique du jeu, ServeurUDP gère le chat, et ServeurJMS publie les victoires ; 
Côté client, MainClient lance l’application, RMIClient dialogue avec le serveur, UDPClient gère le chat, JMSClient reçoit les notifications et l’interface JavaFX affiche le mot à deviner, les lettres mal placées ou absentes,
le chat et la zone de propositions.
Ce projet démontre l’intégration de plusieurs technologies distribuées dans une application Java complète, interactive et pédagogique.

