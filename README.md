# Resource Contracts (Forge 1.12.2)

Mod ID `resourcecontracts`. Двусторонние договоры на добычу и сдачу ресурсов (руды, баррели нефти и газа, предметы)
с серверной валидацией. Внешних зависимостей нет, OreDictionary используется опционально.

## Сборка

Нужен **JDK 8** (ForgeGradle 2.3 не работает на новых JDK) и доступ в интернет к
`files.minecraftforge.net` и `maven.minecraftforge.net` при первой сборке.

```bash
./gradlew setupDecompWorkspace   # один раз, скачивает и деобфусцирует Minecraft/Forge
./gradlew build                  # jar: build/libs/resourcecontracts-1.12.2-1.0.0.jar
./gradlew runClient              # запуск клиента для проверки
```

Gradle wrapper уже настроен на Gradle 4.10.3 (`gradle/wrapper/gradle-wrapper.properties`).
Для IDE: `./gradlew eclipse` или `./gradlew genIntellijRuns`.

> Код написан под Forge 1.12.2-14.23.5.2860 и mappings `stable_39`. В среде, где он создавался, не было доступа к
> серверам Forge, поэтому полная компиляция там не выполнялась. Если `./gradlew build` покажет ошибку, пришлите её текст.

## Проверка на сервере

1. Положите jar в `mods/` сервера Forge 1.12.2 и в `mods/` клиента (мод нужен на обеих сторонах).
2. Запустите сервер. Появятся `config/resourcecontracts/resources.json` и `resourcecontracts.cfg`.
3. Откройте `resources.json` и **замените заглушки `modid:...`** (`modid:tusgen_ore`, `modid:oil_barrel`, `modid:gas_barrel`)
   на реальные registry-имена из вашей сборки (в клиенте F3+H показывает id предмета в подсказке). Затем `/contracts reload`.
4. Сценарий проверки на двух аккаунтах (A и B):
   - A: `/contracts give A` (нужен OP) или скрафтить договор (бумага + чёрный краситель + перо), ПКМ по пустому бланку.
   - A: «Править» → заказчик A, исполнитель B, позиции, срок → «Сохранить» → «Назад» → «Подписать».
   - A передаёт предмет договора игроку B (бросить, сундук, терминал). B открывает его ПКМ и жмёт «Подписать». Статус станет `ACTIVE`.
     Для «открытого договора» подписать может любой игрок, у которого есть предмет.
   - B: кладёт руду / баррели в слоты «Сдача» → «Сдать». Прогресс обновится у обоих.
   - Когда все позиции выполнены, статус `COMPLETED`; A забирает сданное, B награду («Забрать»).
5. Проверка защиты: скопируйте предмет договора в креативе — копия указывает на тот же договор, ресурсов не создаёт.
   Пакет подписи не содержит ника или UUID: сервер сам определяет игрока по соединению.

## Крафты

- Договор: бумага + чёрный краситель + перо (бесформенный).
- Терминал контрактов: `PPP / WIW / WWW` (P — бумага, W — доски, I — железный слиток).

## Жизненный цикл

`DRAFT` → (подпись одной стороны) `PENDING_SIGNATURE` → (обе подписи) `ACTIVE` → `COMPLETED` / `BREACHED`;
`CANCELLED` из `DRAFT`/`PENDING_SIGNATURE`. Создатель может вернуть `PENDING_SIGNATURE` в `DRAFT` («Вернуть в черновик»),
при этом все подписи сбрасываются. Расторжение (`Расторгнуть`) у действующего договора = `BREACHED` по вине нажавшего;
просрочка срока = `BREACHED` по вине исполнителя (проверка раз в 10 секунд).

Сданные ресурсы и внесённая награда хранятся **в реестре договора на сервере**, а не в предмете. Забрать их можно кнопкой
«Забрать»: при `COMPLETED` заказчик получает ресурсы, исполнитель награду; при `BREACHED` всё забирает сторона, не нарушавшая
договор; при `CANCELLED` заказчик получает свою награду обратно.

## resources.json

Файл: `config/resourcecontracts/resources.json` (создаётся из `default_resources.json`). Поля записи:

| поле | описание |
|---|---|
| `key` | уникальный ключ `a-z0-9_` |
| `type` | `block` \| `barrel` \| `item` |
| `registryName`, `oreDict` | нужно хотя бы одно; совпадение по любому из них. `meta` (по умолч. -1 = любая) |
| `nbtMatch` | список `{ "path": "Fluid.FluidName", "value": "oil", "op": "eq" }`; `op`: `eq ne gt gte lt lte exists absent`; путь через точку и `name[0]` |
| `requireFull` | (barrel) засчитывать только полные баррели |
| `countMode` | (barrel) `items` — штуки, `units` — единицы жидкости/газа внутри |
| `amountTag`, `fluidTag`, `capacityTag`, `capacity`, `fluidName` | где в NBT лежит количество / тип / ёмкость; если не заданы, берётся Forge-capability `IFluidHandlerItem` |
| `displayName`, `icon` | ключ локализации или обычный текст; id предмета для иконки (`mod:item@meta`) |
| `enabled` | `false` — скрыть позицию |

Ошибка в JSON при `/contracts reload` не ломает работу: остаётся предыдущая конфигурация, причина выводится в чат.
Тип позиции в договоре (`BLOCK_ORE`, `CONTAINER_BARREL`, `ITEM`) определяется типом ресурса и не подделывается клиентом.

**Руды как блоки.** Сдача идёт предметом: игрок сдаёт добытый предмет-блок руды (`type: block` проверяется по предмету,
как и `item`). Опциональный авто-учёт добычи (`autoTrackMining`) считает сломанные блоки, у баррелей авто-учёта нет.

## Команды

- `/contracts list [all]` — свои договоры (`all` — только OP).
- `/contracts inspect <id>` — подробности (id или префикс от 4 символов; стороны договора или OP).
- `/contracts reload` — перечитать `resources.json` без перезапуска (OP, уровень 2).
- `/contracts give [игрок]` — выдать пустой бланк (OP).

Вывод команд на английском: у консоли сервера нет языковых файлов мода.

## Настройки (`resourcecontracts.cfg`)

`autoTrackMining`, `autoTrackPickup` (по умолчанию **выключены**), `allowSelfContract`, `maxRequired`,
`maxDurationHours`, `maxVaultStacks`, `maxOpenContractsPerPlayer`.

## Защита от подделки и дюпа

- Предмет хранит только UUID; состояние, подписи и ресурсы лежат в `WorldSavedData` (`ContractManager`).
- Клиент шлёт только «сырой» ввод и нажатия кнопок. Сервер сам определяет игрока по соединению, находит ники и UUID
  (онлайн, кэш профилей), проверяет ключи ресурсов по своему `resources.json`, лимиты, статус и права.
- Сдача: предметы извлекаются из слотов сервером и сразу переносятся в реестр договора; недоступные при закрытии GUI
  остатки возвращаются игроку.
- Награда вносится в залог заранее и выдаётся только при выполнении условий.

## Структура

```
com.resourcecontracts
  ResourceContracts, Reference
  common/    CommonProxy, ContractEvents, CommandContracts, ContractsConfig
    contract/  Contract, Position, Party, ContractStatus, PositionKind, ContractManager, ContractService, ClientContracts
    resource/  ResourceConfig (парсер resources.json), ResourceDef, NbtRule, ResourceType, CountMode, ClientResources
    item/ block/
  network/   PacketHandler (SimpleNetworkWrapper), PacketSyncContract, PacketSyncResources, PacketEditContract, PacketContractAction
  registry/  ModItems, ModBlocks, ModTab, RegistryHandler, TileContractDesk
  gui/       GuiHandler, ContainerContract, GuiContractScreen
  client/    ClientProxy, ClientTooltip, ClientUtil
  util/      ResourceMatcher (блоки/баррели/NBT), NbtUtil, TextUtil
```
