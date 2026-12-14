# TREC 2026 - Ràdios Mobile (`com.mobile.radiosmobile`)



Aplicació mòbil nativa per a **Android** centrada en la reproducció d'àudio en directe (emissores de ràdio) i contingut sota demanda (pòdcasts), desenvolupada en **Java** a **Android Studio**.



---



## Índex



- [Sobre el projecte](#sobre-el-projecte)

- [Què s'ha desenvolupat](#què-sha-desenvolupat)

- [Arquitectura i tecnologies](#arquitectura-i-tecnologies)

- [Estructura del projecte](#estructura-del-projecte)

- [API personalitzada](#api-personalitzada)

- [Configuració i posada en marxa](#configuració-i-posada-en-marxa)



---



## Sobre el projecte



**Ràdios Mobile** és una aplicació multimèdia gratuïta, sense subscripcions ni publicitat i amb una interfície minimalista per escoltar ràdio en directe i pòdcasts en el dia a dia (a casa, en mobilitat o al cotxe). El projecte abasta des del disseny visual i la programació nativa fins a la creació d'una API REST pròpia, la integració amb Android Auto i la monitorització d'errors en temps real.



---



## Què s'ha desenvolupat



- **Disseny UI/UX i prototipatge**: creació de les pantalles a **Figma** seguint les directrius de **Material Design 3** (*Material You*), amb paleta en tons blaus clars, targetes flotants i jerarquia tipogràfica basada en *Alfa Slab One* i *Roboto*.

- **Inici dinàmic (`Home`)**: càrrega de continguts des de l'API (bàners en carrusel, emissores de ràdio, pòdcasts, imatges i llistes) mitjançant `RecyclerView` i animació de càrrega tipus *skeleton* (`ShimmerFrameLayout`).

- **Reproductor persistent i en segon pla**: gestió de la reproducció amb **ExoPlayer** (`ExoplayerService`), `MediaLibrarySession`, notificacions del sistema, mini-reproductor desplegable a pantalla completa (`BottomSheetBehavior`), actualització d'EPG, recuperació automàtica davant talls de xarxa i compatibilitat amb **Google Cast**.

- **Detalls de pòdcasts**: vista amb la caràtula, descripció del programa i llistat complet d'episodis.

- **Biblioteca personal**: gestió de **Preferits**, **Historial**, **Baixades**, **Llistes** i secció desplegable de **Recents** amb animació personalitzada.

- **Configuració i automatització**: control de notificacions, volum i reproducció automàtica en iniciar l'aplicació o en connectar un dispositiu Bluetooth (`BluetoothMonitorService`).

- **Integració amb Android Auto**: adaptació de la navegació i dels controls multimèdia per a pantalles de vehicles (Inici, Recents, Biblioteca i Historial).

- **Monitorització i depuració**: integració de **Firebase Crashlytics** per detectar i resoldre errors en temps real relacionats amb els serveis en segon pla i la gestió de metadades.



---



## Arquitectura i tecnologies



| Àmbit | Eines i tecnologies utilitzades |

| :--- | :--- |

| **Llenguatge i IDE** | Java, Android Studio, Gradle (Groovy DSL), `minSdk` API 23 (Android 6.0) |

| **Arquitectura** | Patró **MVVM** (*Model-View-ViewModel*) amb estructura modular |

| **Interfície (UI)** | XML, Material Design 3, `CoordinatorLayout`, `BottomSheetBehavior`, `ShimmerFrameLayout` |

| **Àudio i connectivitat** | ExoPlayer, `MediaLibrarySession`, Google Cast, Android Auto, Bluetooth |

| **Xarxa i dades** | OkHttp (`OkHttpClient`), JSON, feeds RSS, API REST pròpia |

| **Estabilitat** | Firebase Crashlytics i Firebase Analytics |



---



## Estructura del projecte



```text

app/

├── manifests/

│   └── AndroidManifest.xml

├── java/com/mobile/radiosmobile/

│   ├── Activities/      # Activitats principals i pantalles secundàries

│   ├── Adapter/         # Adaptadors per a RecyclerView i llistes

│   ├── Api/             # Connexió i gestió de peticions a l'API

│   ├── Components/      # Components visuals personalitzats

│   ├── Fragments/       # Vistes basades en Fragments (Inici, Biblioteca, Pòdcasts...)

│   ├── Preferences/     # Gestió de preferències i configuració

│   ├── Reciever/        # Receptors d'esdeveniments del sistema

│   ├── Android_Auto/    # Integració amb Android Auto

│   └── Services/        # Serveis en segon pla (ExoplayerService, BluetoothMonitorService...)

├── res/

│   ├── anim/            # Animacions

│   ├── drawable/        # Icones, imatges i recursos gràfics

│   ├── layout/          # Dissenys XML de pantalles i elements

│   ├── values/          # colors.xml, strings.xml, themes.xml

│   ├── menu/            # Menús de navegació i accions

│   ├── xml/             # Configuracions XML addicionals

│   └── font/            # Tipografies personalitzades

└── build.gradle         # Configuració Gradle (Project i Module: app)

```



---



## API personalitzada



S'ha desenvolupat una API REST pròpia protegida mitjançant token d'autenticació (`&api_key=key`):



| Mètode | Endpoint | Descripció |

| :--- | :--- | :--- |

| `GET` | `/api/getHome` | Retorna l'estructura JSON dinàmica de la pantalla d'inici (`slide`, `radios`, `podcasts`, `image`, `list`). |

| `GET` | `/api/getMusic?url={url}` | Retorna el recurs d'àudio sol·licitat. |

| `GET` | `/api/getImage?url={url}` | Retorna la imatge sol·licitada. |

| `GET` | `/api/rss-to-json?url={url}` | Converteix el feed RSS d'un pòdcast a format JSON. |

| `GET` | `/api/getPodcastIvoox?id={id}` | Retorna les dades d'un pòdcast d'Ivoox. |

| `GET` | `/api/version` | Consulta la darrera versió disponible, notes, URL de descàrrega de l'APK i si l'actualització és obligatòria. |



Codis d'estat gestionats: `200 OK`, `400` (token absent o incorrecte), `404` (contingut inexistent), `429` (excés de sol·licituds) i `500` (error intern del servidor).



---



## Configuració i posada en marxa



1. Clonar el repositori i obrir-lo amb **Android Studio**.

2. Afegir el fitxer `google-services.json` dins del directori `app/` per habilitar **Firebase**.

3. Configurar la URL base i la clau d'accés (`api_key`) de l'API al projecte.

4. Sincronitzar **Gradle** i executar l'aplicació en un dispositiu Android (API 23 o superior), emulador o mitjançant *Android Auto Desktop Head Unit*.
