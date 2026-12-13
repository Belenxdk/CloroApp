# EFT DSY1105 · Evaluación del encargo

Fuente de los pesos y mínimos del encargo grupal (20 % de la EFT) según `EFT_DSY1105_Encargo_ Estudiante.pdf`, páginas 3 a 7, Subdirección de Diseño Instruccional, 2025. Las categorías del instrumento son 100 %, 60 %, 30 % y 0 % según el indicador. La estimación es técnica y provisional. La calificación corresponde al docente.

| Indicador | Antes, en `128cee4` | Después de la verificación local | Máx. | Est. |
|---|---|---|---:|---:|
| IE 1.3.1 · POO | Parcial. Modelos e interfaces con poco polimorfismo de negocio explícito | Cumplido. `FieldRule`, `TextRule`, reglas concretas y `ValidationTest` demuestran despacho polimórfico | 10 | 10 |
| IE 2.3.1 · Modularidad y persistencia | Parcial. MVVM y cola existentes, faltaba verificar cierre real | Cumplido. Repositorios separados, cola privada y recuperación en el emulador tras cierre forzado y nueva sesión | 10 | 10 |
| IE 2.3.2 · Colaboración | Parcial. Historial de varios autores | Parcial. Git sí muestra aportes. Trello, tareas compartidas y participación individual continua sin verificar | 10 | 3 |
| IE 2.4.1 · Recursos nativos | No verificable físicamente al inicio | Cumplido en AVD. Captura, cancelación, JPEG, ubicación simulada, canal y notificación local. Hardware físico pendiente | 15 | 15 |
| IE 3.1.1 · Pantallas y navegación | Incumplido en flujos obligatorios de cuenta | Parcial. Cuatro roles, registro, recuperación asistida, perfil, animación y validaciones. Falta recorrer toda combinación visual de roles, errores y tamaños | 15 | 9 |
| IE 3.1.2 · Microservicios | Parcial. Solo tres roles, Identity sin altas y Control con puerto inconsistente | Cumplido en laboratorio. H2 y MySQL 8.4, 75 respuestas HTTP y 5 de reinicio por motor. CRUD, autorización, histórico, Swagger | 20 | 20 |
| IE 3.1.3 · API externa | Parcial. Cliente y pruebas de contrato | Cumplido. Retrofit HTTPS, clima visto en medición, fallos e incompletitud probados | 5 | 5 |
| IE 3.2.1 · Pruebas | Cumplido. 91,40 % de líneas de lógica | Cumplido. 93,15 % de líneas y 74,63 % de ramas. Se reporta también Android completo | 10 | 10 |
| IE 3.3.1 · Firma | No verificable con las credenciales iniciales | Cumplido localmente. JKS dedicado, dos APK verificados e instalación académica en AVD. Entrega externa pendiente | 5 | 5 |
| **Total del encargo** | | **Estimación provisional** | **100** | **87** |

El cálculo supone aceptación de evidencia de emulador y firma local. La entrega del APK y la ubicación del JKS por un canal autorizado siguen pendientes. Si la firma no se acredita en la entrega, este escenario baja a 82. La colaboración exige evidencia auténtica del equipo. Los pesos de esta tabla no permiten calcular la nota individual.

## Mínimos y condiciones externas

- **Cumplidos en el laboratorio**. Caso contextualizado, cuatro roles conectados, almacenamiento externo y local, registro pendiente, recuperación en perfil demo, edición de perfil, formularios, transición de pantallas, dos recursos nativos, microservicios, API, pruebas y firma. El modo local mantiene sus tres perfiles ficticios.
- **Parciales**. Cobertura visual en distintos dispositivos, funcionamiento de producción fuera del laboratorio, trazabilidad de tareas compartidas y comprobación de permisos en todas las versiones de Android.
- **No verificables**. Aprobación y exclusividad del tema entre equipos, actividad de Trello, autorización y fecha límite exacta, publicación y entrega en AVA, y el dominio personal de cada integrante.
- **Defensa individual (80 %)**. El PDF del encargo fija 15 minutos y exige explicar, ejecutar y modificar el proyecto. No presenta una matriz de trece indicadores individuales. La [guía de ensayo](docs/defensa/GUIA_DEFENSA.md) separa trece ejercicios de autoevaluación de cualquier calificación oficial.

Antes de publicar, verificar el plazo y la autorización de Eduardo. La pauta indica nota 1,0 por cambios tardíos o falta de entrega grupal en AVA. Sin formulario individual dentro de plazo la persona no puede defender y recibe 1,0 individual. Un fallo de ejecución puede impedir evaluar los ítems posteriores.

[Pruebas y alcance](docs/VERIFICACION.md) · [Aportes](docs/defensa/APORTES_REALES.md) · [Planificación propuesta](docs/TRELLO.md)
