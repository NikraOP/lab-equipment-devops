# Реальный конфликт слияния в Git

Конфликт возник в `project-notes.md` при слиянии ветки `feature/scenario-b` в `main`.
Обе ветки изменили одну и ту же строку «Основной сценарий» от общего предка.

- `feature/scenario-a` (`f82080b`): уточнила регистрацию прибора в каталоге.
- `feature/scenario-b` (`97db91f`): уточнила бронирование и запись события в журнал.
- Ветка `feature/scenario-a` была слита в `main` коммитом `d421dc0`.
- При `git merge --no-ff feature/scenario-b` Git показал `CONFLICT (content): Merge conflict in project-notes.md`.
- В `project-notes.md` вручную объединены обе мысли в одном сценарии, маркеры конфликта удалены. Результат зафиксирован merge-коммитом `68b921c` с двумя родителями.

Итоговая строка:

> Основной сценарий: лаборант регистрирует прибор в каталоге, студент бронирует доступный прибор, а журнал фиксирует создание брони.

Проверка локальной истории: `git log --graph --oneline --all` и `git show --summary 68b921c`. Граф GitHub: [Insights → Network](https://github.com/NikraOP/lab-equipment-devops/network).
