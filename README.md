# Violet Client (Fabric, Minecraft 1.21.11)

## Сборка
1. Установи JDK 21 и IntelliJ IDEA.
2. Открой эту папку как Gradle-проект и дождись загрузки.
3. В панели Gradle запусти `build` (тестовый запуск: `runClient`).
4. Готовый мод: `build/libs/violet-client-1.1.0.jar`.
5. Положи его в `.minecraft/mods` вместе с Fabric API (нужен Fabric Loader 0.18.1+).

## Управление
- Правый Shift: открыть/закрыть меню
- ЛКМ: вкл/выкл модуль, ПКМ: настройки
- C (удерживать): зум
- T (чат): перетаскивание HUD мышью
- Настройки сохраняются в `config/violet.json`

Правила серверов различаются: например, Fullbright может быть запрещён.
