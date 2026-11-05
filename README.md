# FlashAlert

[![pipeline status](https://gitlab.com/jnda/FlashAlert/badges/master/pipeline.svg)](https://gitlab.com/jnda/FlashAlert/-/commits/master)

**FlashAlert** est une application Android moderne qui fournit une alerte visuelle via le flash de l'appareil photo lors de la réception d'appels, de SMS/MMS ou de notifications.

**FlashAlert** is a modern Android application that provides a visual alert via the camera flash when receiving calls, SMS/MMS, or notifications.

---

## 🇫🇷 Français

Cette application permet d'obtenir une notification lumineuse fiable, particulièrement utile dans les environnements bruyants ou en mode silencieux.

### Fonctionnalités
* **Alertes sur mesure** : Appels entrants, messages SMS/MMS et notifications d'applications (WhatsApp, Telegram, applications bancaires, etc.) avec profils configurables.
* **Filtres intelligents** :
    * Alerte pour tous les contacts ou uniquement ceux enregistrés dans votre répertoire.
    * Désactivation si l'écran est déjà allumé (économie d'énergie).
    * Détection de position (Face-down) : le flash ne s'active pas si le téléphone n'est pas posé à plat (ex: dans votre poche).
* **Gestion d'énergie & Diagnostics** :
    * **Battery Guard (Économiseur de batterie)** : Désactive automatiquement les flashs et annule les alarmes de rappel périodiques si la batterie est faible (seuil configurable, ex: 15%), sauf si l'appareil est en charge.
    * **Diagnostic des permissions** : Écran d'analyse en temps réel pour s'assurer que toutes les permissions requises sont opérationnelles.
* **Options avancées** :
    * Rappels périodiques des notifications non lues (Flash, Son ou les deux).
    * Mode Jour/Nuit automatique basé sur le thème Material 3 du système.
    * Logs de débogage activables à la demande depuis l'UI pour faciliter l'analyse technique sans surcharger la console.

### Permissions
* `CAMERA` : Accès au flash.
* `RECEIVE_SMS` / `RECEIVE_MMS` : Détection des messages entrants.
* `READ_PHONE_STATE` / `READ_CALL_LOG` : Détection des appels entrants.
* `READ_CONTACTS` : Vérification des contacts autorisés.
* `SCHEDULE_EXACT_ALARM` : Planification ultra-précise des rappels périodiques.

---

## 🇺🇸 English

This application provides a reliable light notification, especially useful in noisy environments or when your phone is in silent mode.

### Features
* **Tailored Alerts**: Incoming calls, SMS/MMS messages, and app notifications (WhatsApp, Telegram, banking apps, etc.) with customizable profiles.
* **Smart Filters**:
    * Alert for all callers or only for your contacts.
    * Deactivation if the screen is already on (battery saver).
    * Position detection (Face-down): the flash doesn't trigger if the phone is not lying flat (e.g. in your pocket).
* **Power Management & Diagnostics**:
    * **Battery Guard**: Suspends all flashes and cancels periodic reminder alarms when the battery is low (configurable threshold, e.g. 15%), except when the device is charging.
    * **Permission Diagnostics**: Real-time status dashboard to verify that all necessary authorizations are correctly granted.
* **Advanced Options**:
    * Periodic reminders for unread notifications (Flash, Sound, or both).
    * Automatic Day/Night mode based on system Material 3 theme.
    * On-demand verbose logs enabled via settings for real-time debugging without console overhead.

### Permissions
* `CAMERA`: Access the camera flash.
* `RECEIVE_SMS` / `RECEIVE_MMS`: Detect incoming messages.
* `READ_PHONE_STATE` / `READ_CALL_LOG`: Detect incoming calls.
* `READ_CONTACTS`: Check authorized contacts.
* `SCHEDULE_EXACT_ALARM`: High-precision background reminder scheduling.

---

## Compilation / Build

```bash
./gradlew assembleRelease
```

## Téléchargement / Download

L'application est disponible sur F-Droid :

[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" alt="Get it on F-Droid" height="80">](https://f-droid.org/packages/fr.jnda.android.flashalert/)

---

## Soutenir le projet / Support

Si vous souhaitez soutenir le développement de **FlashAlert** :

[<img src="https://img.shields.io/badge/Buy%20Me%20a%20Coffee-ffdd00?style=for-the-badge&logo=buy-me-a-coffee&logoColor=black" alt="Buy Me A Coffee">](https://buymeacoffee.com/jonda)
[<img src="https://img.shields.io/badge/Liberapay-F6C915?style=for-the-badge&logo=liberapay&logoColor=black" alt="Liberapay">](https://liberapay.com/jonda/donate)

---

## 👥 Contributeurs / Contributors

Merci à tous ceux qui contribuent à **FlashAlert** !  
Consultez la liste complète des contributeurs dans [CONTRIBUTORS.md](CONTRIBUTORS.md).

Pour savoir comment participer au projet, consultez notre guide [CONTRIBUTING.md](CONTRIBUTING.md).



