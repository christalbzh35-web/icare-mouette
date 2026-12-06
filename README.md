# Mouette 🕊️📷

**FR** · [English below](#english)

Télécommande **non officielle** pour les caméras d'action **YI Action** et **YI 4K** : aperçu en direct, photo, vidéo, réglages d'image et galerie avec miniatures, depuis un smartphone Android. Sans compte, sans publicité, sans collecte de données.

## Fonctions
- **Aperçu en direct** de la caméra (flux RTSP), plein écran en mode paysage.
- **Photo** et **vidéo** à distance, avec chronomètre d'enregistrement.
- **Réglages d'image** : résolution vidéo, taille de photo, largeur de plan (large / moyen / étroit selon ce que la caméra autorise), correction fish-eye quand la caméra la propose.
- **Galerie** : miniatures des photos et vidéos de la carte SD, visionneuse plein écran, lecture des vidéos, enregistrement dans le téléphone (Images/Mouette et Films/Mouette).
- Batterie, carte SD, mise à l'heure automatique de la caméra.
- Thème clair ou sombre selon le téléphone.

## Caméras testées
| Caméra | Statut |
|---|---|
| YI Action Camera (modèle d'origine) | testée |
| YI 4K Action Camera (firmware 1.10.9) | testée |
| YI 4K+, YI Lite, autres | non testées (retours bienvenus) |

## Utilisation
1. Allumez la caméra et activez son WiFi.
2. Connectez le téléphone au réseau de la caméra (`YDXJ_…`) ; gardez la connexion même sans internet.
3. Ouvrez Mouette et touchez **Connecter**.

Android 10 ou plus récent requis.

## Installation
Téléchargez le dernier fichier `.apk` dans l'onglet [Releases](../../releases) et installez-le (autorisez l'installation depuis cette source).

## Limites connues
- La largeur de plan « moyen » ou « étroit » dépend de la résolution choisie : la caméra n'en propose qu'à certaines résolutions.
- La correction fish-eye n'est pas disponible dans tous les réglages de la 4K (la caméra le signale).
- La lecture directe de vidéos 4K depuis la caméra peut saccader ; utilisez « Enregistrer » pour les voir sur le téléphone.

## Vie privée
Mouette ne collecte, n'enregistre et n'envoie aucune donnée. Tout transite uniquement entre votre téléphone et la caméra, sur le WiFi de la caméra. L'application n'utilise aucun traceur ni service tiers.

## Avertissement
Projet indépendant, **non affilié à YI Technology**. « YI » est une marque de son propriétaire. À utiliser à vos risques ; l'application modifie quelques réglages de la caméra (résolution, taille de photo, champ de vision, correction fish-eye, heure).

## Compiler
Android Studio ou `gradle assembleDebug` (JDK 17, Android SDK 35). Les APK sont aussi générés par GitHub Actions (`.github/workflows/build.yml`).

## Licence
MIT — voir [LICENSE](LICENSE).

---

## English

**Mouette** is an **unofficial** remote control for **YI Action** and **YI 4K** action cameras: live view, photo, video, image settings and a thumbnail gallery, from an Android phone. No account, no ads, no data collection.

**Features** — live preview (RTSP, full-screen in landscape) · remote photo & video with recording timer · image settings (video resolution, photo size, field of view wide/medium/narrow when the camera allows it, lens-distortion correction when available) · gallery with photo and video thumbnails, full-screen viewer, save to phone (Pictures/Mouette, Movies/Mouette) · battery & SD status, automatic camera clock sync · light/dark theme following the phone.

**Tested cameras** — YI Action Camera (original), YI 4K Action Camera (firmware 1.10.9). Others are untested; feedback welcome.

**How to use** — turn the camera on and enable its Wi-Fi, connect the phone to the camera network (`YDXJ_…`, keep the connection even without internet), open Mouette and tap **Connect**. Android 10+ required.

**Install** — download the latest `.apk` from [Releases](../../releases).

**Privacy** — nothing is collected or sent anywhere; the app only talks to the camera over its own Wi-Fi.

**Disclaimer** — independent project, **not affiliated with YI Technology**. "YI" is a trademark of its owner. Use at your own risk.

**License** — MIT.
