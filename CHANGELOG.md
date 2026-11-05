## 3.0.3
* Arrêt automatique du clignotement infini lors du déverrouillage de l'écran (#102)
* Arrêt immédiat du clignotement infini lors du rejet ou de la suppression de la notification reçue (#102)
* Période de grâce anti-faux positifs pour les appareils sans écran de verrouillage

## 3.0.2
* Correction de la forme du widget 1x1 : passage d'un ovale étiré à un squircle Material 3 moderne (#100)
* Nouveau widget barre de contrôle 4x1 permettant d'activer ou désactiver indépendamment le bouton principal, les appels, les SMS et les notifications (#101)
* Prise en compte du paramètre des notifications d'applications dans le filtrage et synchronisation en temps réel des états

## 3.0.1
* Notification système discrète lors des alertes actives pour historisation Android (#99)
* Option de configuration pour activer ou désactiver la notification d'alerte
* Prise en charge et diagnostic de la permission POST_NOTIFICATIONS (Android 13+)

## 3.0.0
* Refactoring modulaire de NotificationService et des diagnostics de permissions (#88)
* Ajout d'un widget d'écran d'accueil 1x1 avec bascule rapide ON/OFF (#84)
* Flash d'écran avec bordures lumineuses (Edge Lighting) non-bloquantes et couleurs personnalisables (#85)
* Sauvegarde et restauration de la configuration complète en JSON (#86)
* Mise à jour des dépendances et de Gradle 9.7.1

## 2.9.1
* Actualisation dynamique de la liste des applications au chargement de l'écran (#98)
* Détection et ajout automatique en base des nouvelles applications installées (#98)
* Prise en charge des applications SMS et Téléphone personnalisées dans le sélecteur (#98)

## 2.9.0
* Ajout d'un écran d'onboarding en 3 étapes avec demande groupée de permissions au premier lancement (#76)
* Animation visuelle pulsée lors du test de flash de séquence dans la configuration (#77)
* Confirmation visuelle par Snackbars lors de la sauvegarde et modification de profils (#78)
* Liens cliquables et boutons de retour de bugs et soutien dans la page À propos (#79)
* Amélioration de l'accessibilité avec contentDescription et prise en charge des lecteurs d'écran (#80)
* Extension de la couverture des tests unitaires pour DeviceController, TemplateProvider et filtres (#81)

## 2.8.0
* Correction des fuites mémoire de Cursor dans la vérification de contacts (#63)
* Sécurisation des accès concurrents et flags d'état avec @Volatile et AtomicBoolean (#64)
* Nommage du thread du stroboscope FlashAlert-Stroboscope pour le débogage (#65)
* Remplacement de la permission QUERY_ALL_PACKAGES par un élément <queries> ciblé (#66)
* Suppression du deep link inutilisé app://flashalert (#67)
* Configuration des règles ProGuard pour préserver les numéros de ligne et entités Room (#68)
* Conservation de la sauvegarde automatique pour la continuité utilisateur (#69)
* Correction de la typo inserAppItem en insertAppItem (#70)
* Suppression de notifyDataSetChanged() après submitList() pour les animations DiffUtil (#71)
* Migration vers ActivityResultContracts dans MainActivity (#72)
* Remplacement d'adapterPosition par bindingAdapterPosition (#73)
* Sécurisation du scope coroutine d'accès DB sur Dispatchers.IO (#74)
* Traduction et externalisation des chaînes de caractères UI vers strings.xml (#75)

## 2.7.0
* Implémentation des heures silencieuses pour couper les flashs et rappels sur une période définie (#48)
* Configuration des règles de sauvegarde et d'extraction des données pour Android 12+
* Améliorations et corrections diverses pour Android 13+ (détection des conversations, simulateur de debug, traductions) (#61)

## 2.6.6
* Résolution d'un crash au démarrage ou à la réception de notifications sur Android 9 (#60)
* Correction du problème de sélection de langue (fallback anglais) et traduction française (#59)

## 2.6.4
* Ajout d'un tableau de bord de diagnostic interactif pour tester et accorder les permissions
* Optimisation des rappels de notifications périodiques pour une fiabilité maximale sous Doze
* Ajout d'options de délais et intervalles de rappels plus précis (1, 2, 5 minutes) (#42)
* Résolution des exceptions de cycle de vie et nettoyage automatique des anciennes tâches WorkManager
* Intégration de la documentation Permissions.md explicative et mise à jour de la page À propos
## 2.4.0
* Refonte complète de la documentation et des métadonnées (Français, Anglais, Allemand)
* Mise à jour des descriptions du magasin pour une meilleure clarté
* Amélioration de la structure du README
## 2.3.0
* Ajout d'un controle sur la priorité des notifications
* Mise à jour des dépendances
## 2.2.5
* Mise à jour des dépendances
* Correction sur une erreur liée à la vérification du terminal à plat
* Correction sur une erreur liée à l'utilisation de la caméra
## 2.2.1
* Mise à jour des dépendances
* Support Android 13
## 2.2.0
* Corrections internes
* Le flash est différent sur un evenement appel, sms ou Notification
* Mise à jour des dépendances
* Test sur android 12
## 2.1.0
* Mise à jour des librairies
* Corrections sur des actions dépréciées
* Suppression des fichiers inutilisés
* Amélioration du changement de thème
## 2.0.9
* Correction pour Android 11
* Suppresion du contrôle du son environnant pour android 11+ ( impossible de garder la permission micro )
* Corrections internes
## 2.0.8
* Correction sur le slider de son
* Ajout d'un délai entre deux alertes
## 2.0.7
* Contrôle du son environnant
## 2.0.6
* Détection si le téléphone est à plat
## 2.0.5
* Ajout d'une tuile pour android 24+
## 2.0.4
* Ajout de la langue allemande
* Mise de la langue EN par défaut
## 2.0.3
* Passage de gradle 5.3 à gradle 4.10.1
## 2.0.2
* Sécurisation du wrapper gradle
## 2.0.1
* Notification sur les applications
## 1.9.5
* Suppression des dépendances google
