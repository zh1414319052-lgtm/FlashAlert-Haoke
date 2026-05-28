# Permissions / Autorisations

This document describes the permissions required by **FlashAlert** and why they are used.
Ce document décrit les autorisations requises par **FlashAlert** et pourquoi elles sont utilisées.

---

## 🇫🇷 Français

### 1. Appareil Photo / Camera (`android.permission.CAMERA`)
*   **Pourquoi ?** Requis uniquement sur les anciennes versions d'Android (inférieures à Android 11 / SDK 30) pour accéder au matériel de la LED physique et faire clignoter le flash.
*   **Sécurité** : Cette permission n'est **plus déclarée ni demandée** sur les versions récentes d'Android (Android 11 et plus), car le système permet désormais de contrôler la LED de manière totalement anonyme et sécurisée.

### 2. Accès aux Notifications (`BIND_NOTIFICATION_LISTENER_SERVICE`)
*   **Pourquoi ?** Indispensable pour écouter l'arrivée de nouvelles notifications d'applications (comme WhatsApp, Signal, etc.) afin de planifier les rappels réguliers pour les notifications non lues.
*   **Sécurité** : C'est une autorisation système sécurisée. FlashAlert lit uniquement le nom du paquet de l'application émettrice pour savoir s'il doit clignoter, et ne stocke ni ne transmet aucune donnée personnelle ou contenu de message.

### 3. SMS (`android.permission.RECEIVE_SMS`, `android.permission.RECEIVE_MMS`)
*   **Pourquoi ?** Utilisé pour faire clignoter instantanément la LED lors de la réception d'un SMS ou d'un MMS entrant.

### 4. Appels et État du Téléphone (`android.permission.READ_PHONE_STATE`, `android.permission.READ_CALL_LOG`)
*   **Pourquoi ?** Permet de faire clignoter le flash en temps réel lors d'un appel entrant, et d'arrêter immédiatement le clignotement dès que l'appel est décroché, rejeté, ou manqué.

### 5. Contacts (`android.permission.READ_CONTACTS`)
*   **Pourquoi ?** Optionnel. Utilisé uniquement si vous activez le filtre de contacts pour limiter les alertes flash uniquement aux personnes présentes dans votre répertoire de contacts.

### 6. Alarmes Exactes (`android.permission.USE_EXACT_ALARM`, `android.permission.SCHEDULE_EXACT_ALARM`)
*   **Pourquoi ?** Requis sur les versions récentes d'Android (Android 13 et plus) pour réveiller le processeur de manière extrêmement précise à l'intervalle configuré (ex: toutes les 2 minutes), même lorsque le téléphone est en veille profonde (Mode Doze), garantissant la fiabilité des rappels sans vider la batterie.

---

## 🇬🇧 English

### 1. Camera (`android.permission.CAMERA`)
*   **Why?** Only required on older Android versions (below Android 11 / SDK 30) to access the physical LED flash hardware.
*   **Privacy**: This permission is **neither declared nor requested** on modern Android versions (Android 11 and above), as the OS allows anonymous and secure LED flashlight control.

### 2. Notification Access (`BIND_NOTIFICATION_LISTENER_SERVICE`)
*   **Why?** Required to detect incoming notification events (e.g. WhatsApp, Signal) in order to schedule periodic flash reminders for unread notifications.
*   **Privacy**: This is a secure system service. FlashAlert only inspects the sender application's package name to decide if it should blink, and never reads, stores, or transmits your actual message content or personal data.

### 3. SMS (`android.permission.RECEIVE_SMS`, `android.permission.RECEIVE_MMS`)
*   **Why?** Used to trigger instant flashlight blinks when a new SMS or MMS is received.

### 4. Phone Calls (`android.permission.READ_PHONE_STATE`, `android.permission.READ_CALL_LOG`)
*   **Why?** Used to blink the flash in real-time during an incoming call, and to stop blinking immediately as soon as the call is answered, declined, or missed.

### 5. Contacts (`android.permission.READ_CONTACTS`)
*   **Why?** Optional. Only used if you enable the contacts filter option, to restrict flash alerts to known contacts in your address book.

### 6. Exact Alarms (`android.permission.USE_EXACT_ALARM`, `android.permission.SCHEDULE_EXACT_ALARM`)
*   **Why?** Required on recent Android versions (Android 13 and above) to schedule precise, battery-friendly reminder wake-ups at exact times, even in deep standby (Doze mode), ensuring reliable reminder delivery.
