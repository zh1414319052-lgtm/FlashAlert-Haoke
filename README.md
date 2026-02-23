# FlashAlert

[![pipeline status](https://gitlab.com/jnda/FlashAlert/badges/master/pipeline.svg)](https://gitlab.com/jnda/FlashAlert/-/commits/master)

**FlashAlert** est une application Android qui fournit une alerte visuelle via le flash de l'appareil photo lors de la réception d'appels, de SMS/MMS ou de notifications.

**FlashAlert** is an Android application that provides a visual alert via the camera flash when receiving calls, SMS/MMS, or notifications.

---

## 🇫🇷 Français

Cette application permet d'obtenir une notification lumineuse fiable, particulièrement utile dans les environnements bruyants ou en mode silencieux.

### Fonctionnalités
* **Alertes sur mesure** : Appels entrants, messages SMS/MMS et notifications d'applications (WhatsApp, Telegram, applications bancaires, etc.).
* **Filtres intelligents** :
    * Alerte pour tous les contacts ou uniquement ceux enregistrés dans votre répertoire.
    * Désactivation si l'écran est déjà allumé (économie d'énergie).
    * Détection de position : le flash ne s'active pas si le téléphone est dans votre poche (détecté s'il n'est pas "à plat").
* **Options avancées** :
    * Outrepasser le mode "Ne pas déranger" pour les alertes critiques.
    * Mode Jour/Nuit automatique basé sur le thème du système.
    * Contrôle du bruit environnant (disponible sur les versions Android < 11).

### Permissions
* `CAMERA` / `FLASHLIGHT` : Accès au flash.
* `RECEIVE_SMS` / `RECEIVE_MMS` : Détection des messages entrants.
* `READ_PHONE_STATE` / `READ_CALL_LOG` : Détection des appels entrants.
* `READ_CONTACTS` : Vérification des contacts autorisés.
* `RECORD_AUDIO` : Détection du niveau sonore ambiant.

---

## 🇺🇸 English

This application provides a reliable light notification, especially useful in noisy environments or when your phone is in silent mode.

### Features
* **Tailored Alerts**: Incoming calls, SMS/MMS messages, and app notifications (WhatsApp, Telegram, banking apps, etc.).
* **Smart Filters**:
    * Alert for all callers or only for your contacts.
    * Deactivation if the screen is already on (battery saver).
    * Face-down detection: the flash doesn't trigger if the phone is in your pocket (detected if not lying flat).
* **Advanced Options**:
    * Override "Do Not Disturb" mode for critical alerts.
    * Automatic Day/Night mode based on system theme.
    * Ambient noise control (available on Android versions < 11).

### Permissions
* `CAMERA` / `FLASHLIGHT`: Access the camera flash.
* `RECEIVE_SMS` / `RECEIVE_MMS`: Detect incoming messages.
* `READ_PHONE_STATE` / `READ_CALL_LOG`: Detect incoming calls.
* `READ_CONTACTS`: Check authorized contacts.
* `RECORD_AUDIO`: Detect ambient noise levels.

---

## Compilation / Build

```bash
./gradlew assembleRelease
```

## Téléchargement / Download

L'application est disponible sur F-Droid :

[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" alt="Get it on F-Droid" height="80">](https://f-droid.org/packages/fr.jnda.android.flashalert/)
