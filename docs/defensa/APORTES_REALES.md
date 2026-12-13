# Aportes identificables en Git

El repositorio usa los nombres de autor guardados en Git. La coincidencia del correo institucional permite identificar estos commits. Las cuentas compartidas y los nombres de autor sin otro vínculo se dejan sin asignar.

| Commit | Autor registrado | Cambios visibles |
|---|---|---|
| `0df414d` | URDEON, correo institucional de Eduardo | V2.1 de `appFuncional`. Actualiza Kotlin/Compose, repositorio, ViewModel, modelos, pruebas, backend Python y documentación. |
| `780760f` | Belén | Agrega modelo de datos en `feature/ui`. |
| `a16c049` | MP-Alumno, correo institucional de Belén | Agrega modelos, umbrales y repositorio común. |
| `ffc2690` | Belén Conalef Muñoz | Merge del PR #2 desde `app-demo-ejemplo` hacia `main`. |
| `d0c39be`, `c63a8ee`, `7fe231e`, `acb2adc` | MP-Alumno, cuenta académica genérica | Demo, configuración de Git, descripción y proyecto inicial. Autor personal sin confirmar. |
| `f8dbe49` y `41f04f9` | Codex | Integración de Spring Boot y funciones de campo, documentación y pruebas históricas. |
| `f0dae06` y `128cee4` | URDEON | Ajuste previo de puerto del laboratorio e integración de EV4 en main. |

Comprueba las ramas con `git log --all --graph --oneline --decorate` y un cambio concreto con `git show --stat COMMIT`. `git shortlog -sn origin/main` arroja tres commits de MP-Alumno, tres de URDEON, dos de Codex y uno de Belén Conalef Muñoz. La referencia `feature/ui` se inspecciona por separado. No atribuyas todos los commits con un alias compartido a una sola persona.

Los commits locales posteriores a `128cee4` en `eduCloroApp-eft` utilizan la identidad existente de Git y corresponden a una revisión asistida. El equipo debe revisar, comprender y poder justificar el código. El nombre de autor por sí solo no acredita dominio personal ni trabajo compartido. Vincula únicamente tareas, revisiones y fechas reales que puedan demostrarse.
