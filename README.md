# F7 Manager

App Android para gestionar un equipo de fútbol 7.

## Qué hace

- **Primer arranque**: creas tu equipo (nombre y, si quieres, escudo) y das de alta a tus jugadores (nombre, dorsal y posición).
- **Equipo** (pantalla principal): campo de fútbol 7 con tus jugadores colocados.
  - Elige la formación: 3-2-1, 2-3-1, 3-1-2, 2-2-2, 3-3, 2-1-2-1 o 1-3-2.
  - Pulsa un puesto para elegir al jugador de una lista. Si eliges a alguien que ya estaba en otro puesto, se intercambian.
  - Debajo del campo aparece el apartado de **suplentes** (todos los que no están en el campo).
  - El **escudo** del club aparece junto al nombre del equipo.
- **Personalizar equipo** (icono ⚙ arriba a la derecha): nombre, escudo, **color principal** de la interfaz y **color del texto** de los jugadores en el campo, con vista previa.
- **Jugadores**: añadir, editar y borrar, con partidos jugados y goles de cada uno.
- **Partidos**:
  1. *Nuevo partido*: nombre del rival, fecha, **hora** y **convocados**.
  2. Después eliges formación y **titulares** entre los convocados (parte de la alineación actual).
     Al crearlo puede abrir **Google Calendar** con el evento "⚽ Rival" ya rellenado (también desde el detalle del partido).
  3. **Importar partidos de la liga** (menú ⋮ de Partidos): carga las 18 jornadas de C.D.E. Vascón La GRUA (LUNES HORTALEZA-MANOTERAS) con fecha, hora, instalación y local/visitante; los jugados entran cerrados con su resultado. No duplica partidos que ya tuvieras. Se puede cargar un JSON más reciente.
     **Añadir pendientes a Google Calendar**: crea (o actualiza) de una vez los eventos "⚽ Rival" de los partidos pendientes en el calendario que elijas.
  4. Mientras el partido no esté cerrado puedes **editar la convocatoria y la alineación**.
  5. Al terminar, **cierras el partido** con el resultado y los **goleadores**. El resultado se puede editar luego.
- **Clasificación**: tabla del grupo LUNES HORTALEZA-MANOTERAS de la Liga Diario (con el resto de grupos del archivo en pestañas), tu equipo resaltado y los últimos resultados. Con ↻ cargas un JSON más reciente desde el móvil (por ejemplo, de Google Drive).

Los datos se guardan en el móvil (base de datos Room), sin conexión a internet.

## Cómo abrirlo

1. Android Studio → *File › Open* → selecciona esta carpeta (`F7Manager`).
2. Espera a que termine el *Gradle sync* (la primera vez descarga dependencias).
3. Pulsa ▶ *Run* con un emulador o un móvil conectado (Android 8.0 o superior).

## Tecnología

Kotlin 2.1 · Jetpack Compose (Material 3) · Room 2.6 · Navigation Compose · AGP 8.7 · Gradle 8.11 · minSdk 26 / targetSdk 35.

## Estructura

```
app/src/main/java/com/f7manager/
├── MainActivity.kt          Arranque: pantalla de creación de equipo o app principal
├── F7App.kt                 Application con el repositorio
├── data/                    Room: entidades, DAOs, base de datos y repositorio
├── model/Formations.kt      Formaciones de fútbol 7 y posición de cada puesto en el campo
└── ui/
    ├── F7MainApp.kt         Navegación y barra inferior (Equipo, Jugadores, Partidos)
    ├── ViewModels.kt
    ├── components/          Campo de fútbol, selector de jugadores, diálogos
    └── screens/             Pantallas
```
