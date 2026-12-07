# NOTES (карта проекта AssetsExtractor)

Клиентский мод NeoForge 1.21.1, modid `assets_extractor`, пакет `com.assetsextractor`, автор saiYa, MIT. Для авторов ресурспаков. Зависимостей от чужих модов нет: всё читается рефлексией.
Сборка: GitHub Actions (локально без библиотек Minecraft не собрать; ядро `core` компилируется и тестируется обычным `javac`).

## Где что лежит (`src/main/java/com/assetsextractor`)
- `AssetsExtractor` — вход мода, вешает команду. `Extractor` — константы, логгер, `PACK` (`assets_extractor`), `PACK_FORMAT` (34).
- `ExtractorCommand` — `/assetsextractor`: `help`, `export entity`, `export armor|item` (заглушки «пока нет»).
- `export/EntityExporter` — единственное, что знает Minecraft: берёт моба под прицелом, находит рендерер и модель (`LivingEntityRenderer.getModel()`, иначе первое поле типа `Model`), текстуру (`getTextureLocation`), копирует PNG из ресурсов, собирает zip.
- `core/` — чистая Java без Minecraft (проверяется `javac` и `tools/reader-test`):
  - `Reflect` — чтение полей и методов по имени; `Json` — маленький писатель JSON (числа округляются до 4 знаков);
  - `LLibraryReader` — читает модель LLibrary в дерево `PartNode`/`CubeNode`;
  - `ModelDocument` — собирает JSON-файл модели (`assets_extractor:model` v1); `FormatDoc` — текст `FORMAT.txt`; `ExportBundle` — файлы и запись zip.
- Ресурсы: `lang/{en_us,ru_ru}.json` (ключи `assets_extractor.cmd.*`).

## Как устроена модель LLibrary (проверено по байткоду из Mowzie's Mobs 1.8.2)
- `BasicModelBase.boxList` — все части; `BasicModelRenderer.childModels` — иерархия; поля позы: `rotationPoint*`, `rotateAngle*`, `defaultPosition*`, `defaultRotation*`, `scale*`, `opacity`, `showModel`.
- Имя части — имя поля класса модели, которое её держит (у `ModelWroughtnaut` около 80 публичных полей `AdvancedModelRenderer`: `chest`, `head`, `axeBladeLeft`...).
- `ModelBox(texU, texV, x, y, z, dx, dy, dz, deltaX, deltaY, deltaZ, mirror, texW, texH)`: хранит `posX1..posZ2` = origin и origin+size БЕЗ inflate; шесть `TexturedQuad` с UV вершин (нормированные, делить не надо: `u * texW`). Раскладка как у ванильного куба: down (u1..u2, v0..v1), up (u2..u3, v0..v1), west (u0..u1, v1..v2), north (u1..u2, v1..v2), east (u2..u4, v1..v2), south (u4..u5, v1..v2), где u0=texU, u1=u0+dz, u2=u1+dx, u3=u2+dx, u4=u2+dz, u5=u4+dx, v0=texV, v1=v0+dz, v2=v1+dy.
- Обратный расчёт: texU = minU(нижней грани) − dz, texV = minV(нижней); inflate = origin − min(вершины); mirror = у грани на минимальном x область UV начинается не с texU, а с texU+dz+dx (при mirror нормали остаются наружными, их знак не годится). Результат сверяется с раскладкой (`uv_exact`).
- Анимации Железнокованного, Frostmaw, Foliaath, Grottol, Naga (`MowzieEntityModel`) заданы в коде ключевыми кадрами (`startKeyframe`/`endKeyframe`, `*_ANIMATION`), не файлами. Часть мобов Mowzie (Umvuthana, Umvuthi, Sculptor, Elokosa, Bluff...) уже на GeckoLib и имеет `.geo.json`/`.animation.json`: экспорт им не нужен.
- Born in Chaos: броня и предметы на `LayerDefinition`+`ModelLayerLocation` (21 класс в `client/model`), мобы на GeckoLib.

## Пайплайн
**Сделано**
- 0.1.0: каркас, `export entity` для моделей LLibrary, формат `assets_extractor:model` v1, zip-ресурспак с `FORMAT.txt` и `REPORT.txt`. Читалка проверена на настоящем байткоде `ModelBox` (60 коробок, 0 расхождений).

**Дальше, по порядку**
1. Проверка в игре на Железнокованном (`mowziesmobs:ferrous_wroughtnaut`): имена частей, число частей и кубов, текстура. По логу `latest.log` (строки `Export of ...`) поправить найденное.
2. Подмена геометрии из пака («метод Б»): после загрузки ресурсов найти те же части по имени и заменить `cubeList` (публичное поле; `ModelBox` создаётся конструктором через рефлексию), опционально `pivot`. Анимации кода продолжают работать на новых формах. Ключ файла в паке: `assets/<ns>/assets_extractor/entity/<id>.json`. Недостающие части не удалять: пустая часть + запись в лог.
3. Броня на `LayerDefinition` (Born in Chaos): экспорт (`ModelPart`-дерево, нужны доступ к закрытым полям `cubes`) и подмена `LayerDefinition` из пака.
4. `export item` (предмет в руке).
5. По желанию: позы по кадрам и замена анимаций через GeckoLib («метод А»).

## Правила работы (от владельца проекта)
- Одна задача за раз. Без тяжёлых решений и костылей. Архив проекта присылать с каждой версией.
- Каждая новая фишка сразу получает проверку в логе и в `REPORT.txt`.
- В каждом обновлении удалять неиспользуемое. Версия в `gradle.properties` (`modVersion`).
