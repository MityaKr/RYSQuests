# 03 · API

Публичный API живёт в пакете `works.repka.rysquests.api`. Всё остальное внутреннее и может меняться. Модам семьи RYS не нужно зависеть от RYSQuests: задания книги двигает контракт ядра `works.repka.ryscore.quest.QuestsApi` (RYSCore 1.21), RYSQuests его реализует. Документ сверен с кодом 0.2.25 (04.12.2026).

## Что есть

| Класс | Сторона | Что делает |
|---|---|---|
| `QuestsApi` | сервер | книга, стадии, сделанные квесты, коллекции достижений, счётчики и прогресс задач; в KubeJS это `RYSQuests` |
| `WalletApi` | сервер | монеты игрока и казна команды; в KubeJS это `RYSQuestsWallet` |
| `QuestCompletedEvent` | сервер | событие NeoForge: все задачи квеста выполнены |
| `QuestRegistries` | обе | ключи реестров типов задач и наград |
| `TaskType`, `RewardType` | обе | тип задачи или награды: кодек для `type` в JSON |
| `StageProvider` | сервер | источник стадий для `stage_required` |
| `ScriptHooks` | сервер | как скриптовый мод отвечает за задачи и награды `rysquests:script` |
| `ryscore.quest.QuestsApi` | сервер и клиент | контракт ядра для модов семьи: счётчики и прогресс задач, на клиенте «открыть книгу на квесте», без зависимости от RYSQuests |

Всё серверное вызывается из потока сервера.

## Открыть книгу из мода (0.2.32)

Клиент, главный поток, зависимость только от RYSCore 1.30.

```java
QuestsApi quests = QuestsApi.get();
ResourceLocation step = quests.storyStep();                // текущий шаг сюжета или null
if (step != null) {
    quests.openQuest(step);                                // книга на этом квесте
} else {
    quests.openBook();                                     // книга, как её клавишей
}
```

`openQuest` отвечает `false` и ничего не открывает, если такого квеста нет, книга ещё не пришла с сервера или игроку рано о нём знать (скрытый, за стадией). Без RYSQuests все три вызова отвечают «нет». `storyStep` не зависит от того, снял ли игрок шаг с экрана.

**Место для квеста.** Мод даёт месту имя, квест пишет его в `"pointer"`:

```java
Places.provide(ResourceLocation.parse("corebreaker:iron_rock"), () -> rock == null ? null
    : Places.Place.builder(Level.OVERWORLD, rock.getCenter()).name(Component.translatable("corebreaker.place.iron_rock")).radius(8).build());
```

## Счётчики и прогресс задачи из кода (0.2.25)

Два пути, оба по владельцу прогресса. Владелец это UUID игрока или команды: книга сама приводит его к своему режиму (`progress_mode`). В режиме `team` игрок считается за свою команду, в `server` за сервер, в `solo` за себя. Владелец может быть не в игре.

**Именованный счётчик.** Число владельца под id вида `prolom:sections`, хранится в сохранении мира (`rysquests_progress.dat`, ключ `counters`), не бывает меньше 0. Задачи `rysquests:counter` с этим id читают его сами: мод не знает, какие квесты его ждут. Задача берёт наибольшее значение, которое счётчик набрал, пока квест открыт; квест, открытый позже, сразу видит накопленное. Открытые квесты читают счётчик раз в секунду при опросе участника в игре, квесты не в игре при его входе.

```json
{
  "type": "rysquests:counter",
  "counter": "prolom:sections",
  "count": 10,
  "title": "prolom.quest.sections",
  "icon": "prolom:breach_core"
}
```

- `counter` обязателен, `count` цель (по умолчанию 1), `title` и `icon` (предмет у строки задачи) необязательны.
- Без `title` строка называется по переводу `counter.<namespace>.<path>` (`counter.prolom.sections`), без перевода по id счётчика.
- В книге строка как у задачи земли: «Набрать: … ×10», под ней «4 из 10 · засчитается само» и полоса прогресса.
- В повторяемом квесте счётчик не обнуляется с новым кругом: проверка книги предупреждает (`repeatable_passive`), как для статистики.
- Счётчик остаётся у владельца: при переходе игрока в другую команду он не переносится.

**Прогресс отдельной задачи.** Значение одной задачи одного квеста, номер задачи с 0, от 0 до цели. Квест, у которого все задачи выполнены, завершается: при участнике в игре сразу, с событием и уведомлением, как от команды оператора; у владельца не в игре при входе. Закрытый квест хранит значение и завершится, когда откроется. Задача, которую книга опрашивает сама (предметы в инвентаре, статистика, счётчик), может перезаписать значение при следующем опросе, поэтому путь годится для задач без своего опроса: убийства, флажок, свой тип задачи мода. Сделанный квест (и повторяемый до нового круга) не меняется, ответ `false`.

### Java: мод семьи через ядро

Зависимость только от RYSCore 1.21 и выше. Без RYSQuests чтение отвечает 0 (задача -1), запись ничего не делает, `present()` ложь.

```java
import works.repka.ryscore.quest.QuestsApi;

QuestsApi quests = QuestsApi.get();
UUID owner = quests.ownerOf(player);                       // или UUID команды из TeamsApi
ResourceLocation sections = ResourceLocation.parse("prolom:sections");
long now = quests.addCounter(owner, sections, 1);          // прибавить, вернёт новое значение
quests.setCounter(owner, ResourceLocation.parse("prolom:held"), minutesHeld);
long held = quests.counter(owner, ResourceLocation.parse("prolom:held"));

ResourceLocation quest = ResourceLocation.parse("mypack:ch1/first_machine");
quests.setTaskProgress(owner, quest, 0, 1);                // задача 0 квеста выполнена
quests.addTaskProgress(owner, quest, 1, 5);
int value = quests.taskProgress(owner, quest, 1);          // -1, если нет квеста или задачи
```

### Java внутри RYSQuests или с жёсткой зависимостью

Те же методы статикой `works.repka.rysquests.api.QuestsApi`, с UUID или с `ServerPlayer`:

```java
QuestsApi.addCounter(player, ResourceLocation.parse("mypack:boilers"), 1);
QuestsApi.setTaskProgress(QuestsApi.progressOwner(player), quest, 0, 3);
```

### KubeJS (серверные скрипты)

```js
// счётчик: котлы, запущенные игроком (его командой в командной книге)
BlockEvents.placed('mypack:boiler', e => {
  if (e.player) RYSQuests.addCounter(e.player, 'mypack:boilers', 1)
})
const boilers = RYSQuests.counter(player, 'mypack:boilers')
RYSQuests.setCounter(player, 'mypack:boilers', 0)

// прогресс задачи 0 квеста
RYSQuests.addTaskProgress(player, 'mypack:ch1/hunt', 0, 1)
const kills = RYSQuests.taskProgress(player, 'mypack:ch1/hunt', 0)
```

### Команды (оператор, уровень 2)

```
/rysquests counter get <игрок> <счётчик>                       ответ: значение (для /execute store)
/rysquests counter set <игроки> <счётчик> <значение>
/rysquests counter add <игроки> <счётчик> <число>              число может быть отрицательным
/rysquests task get <игрок> <квест> <номер>
/rysquests task set <игроки> <квест> <номер> <значение>
/rysquests task add <игроки> <квест> <номер> <число>
```

Несколько игроков одной команды меняют счётчик и задачу один раз: команда работает по владельцам. Подсказки предлагают счётчики из задач книги и квесты книги.

## QuestsApi (сервер)

`works.repka.rysquests.api.QuestsApi`, статические методы; в серверных скриптах KubeJS это `RYSQuests`.

```java
QuestBook book();                                                    // текущая книга
void registerStageProvider(StageProvider provider);
boolean setCompleted(ServerPlayer player, ResourceLocation quest, boolean completed);   // сделать или сбросить для команды игрока
UUID progressOwner(ServerPlayer player);                             // команда, игрок или сервер, по режиму книги
boolean isCompleted(UUID owner, ResourceLocation quest);             // сделан сейчас или в прошлом круге (0.2.9)
boolean isCompleted(ServerPlayer player, ResourceLocation quest);
Set<ResourceLocation> completed(UUID owner);                         // новый набор, можно менять
Set<ResourceLocation> completed(ServerPlayer player);
boolean collect(MinecraftServer server, String owner, String achievement, String item);   // отметка коллекции (0.2.8, ADR-62)
boolean collect(ServerPlayer player, String achievement, String item);
long counter(UUID owner | ServerPlayer player, ResourceLocation counter);                  // 0.2.25, выше
long setCounter(…, ResourceLocation counter, long value);
long addCounter(…, ResourceLocation counter, long delta);
int taskProgress(…, ResourceLocation quest, int task);
boolean setTaskProgress(…, ResourceLocation quest, int task, int value);
boolean addTaskProgress(…, ResourceLocation quest, int task, int delta);
```

- Сделан значит сделан сейчас или в прошлом круге повторяемого квеста, как считает открытие следующих квестов (`QuestProgress.everDone`). Владелец может быть не в игре, читается сохранённый прогресс; без запущенного сервера ответ `false`, пустой набор, 0.
- `collect` отмечает предмет коллекции достижения для переноса отметок из своего скрипта; повтор ничего не меняет.
- Старый путь `ProgressStore.get(server).allProgress()` через `Java.loadClass` работает, но это не API и может меняться.

```js
RYSQuests.isCompleted(RYSQuests.progressOwner(player), 'repys:a2_chronicle/dungeon')
RYSQuests.collect(player, 'repys:collection_awakened_cores', 'mypack:core_fire')
```

## WalletApi (сервер)

`works.repka.rysquests.api.WalletApi`, в KubeJS `RYSQuestsWallet`. Монеты по валютам, у игрока и в казне команды.

```java
long balance(ServerPlayer player, String currency);
long treasury(ServerPlayer player, String currency);
void deposit(ServerPlayer player, String currency, long amount);
boolean depositTreasury(ServerPlayer player, String currency, long amount);   // false без команды
boolean withdraw(ServerPlayer player, String currency, long amount);          // false, если не хватает
long exchange(ServerPlayer player, String item, String currency, int items, long coins);       // предметы из инвентаря в монеты
long exchangeHeld(ServerPlayer player, String item, String currency, int items, long coins);   // то же из руки
```

Подробно в `for-pack-authors.md`, пример блока-обменника в `examples/kubejs/`:

```js
BlockEvents.rightClicked('mypack:exchanger', e => {
  const coins = RYSQuestsWallet.exchangeHeld(e.player, 'oldmod:silver_coin', 'coin', 10, 1)
  if (coins > 0) e.cancel()
})
```

## Событие

```java
NeoForge.EVENT_BUS.addListener((QuestCompletedEvent e) -> {
    UUID team = e.team();               // владелец прогресса
    ResourceLocation quest = e.quest();
    ServerPlayer player = e.player();   // кто выполнил последнюю задачу
});
```

Других событий у мода нет, отменяемых тоже. Квест, завершённый у владельца не в игре, шлёт событие при входе участника.

## Реестры типов

```java
QuestRegistries.TASK_TYPES     // rysquests:task_type, Registry<TaskType<?>>
QuestRegistries.REWARD_TYPES   // rysquests:reward_type, Registry<RewardType<?>>

public interface TaskType<T extends TaskDef> { MapCodec<T> codec(); }
public interface RewardType<R extends RewardDef> { MapCodec<R> codec(); }
```

Тип это только кодек для поля `type` в JSON задачи или награды. Свой тип задачи мода книга не опрашивает: значение ему ставит мод через `setTaskProgress`. Если задача считает число, проще взять `rysquests:counter` и звать `addCounter`. Встроенные задачи: `item`, `checkbox`, `advancement`, `stat`, `kill`, `visit`, `fluid`, `script`, `xp`, `collection`, `claims`, `counter`, `build`; формат в `02-data-format.md`.

## Стадии

```java
public interface StageProvider {
    ResourceLocation id();
    boolean has(ServerPlayer player, String stage);
    void grant(ServerPlayer player, String stage);
}
QuestsApi.registerStageProvider(provider);
```

Встроенный провайдер `rysquests:advancements`: стадия это id продвижения. При нескольких провайдерах стадия есть, если её подтвердил любой; `grant` уходит всем.

## Скрипты (ScriptHooks и KubeJS)

`ScriptHooks.set(handler)` ставит скриптовый мод: `taskProgress(player, script, current)` отвечает за задачи `rysquests:script`, `reward(player, script)` за награды. Без обработчика задача стоит, награда ничего не делает. Плагин KubeJS ставит свой обработчик, только если KubeJS установлен.

```js
RYSQuestsEvents.completed(e => console.info(e.quest + ' ' + e.player.username))
RYSQuestsEvents.completed('repys:power/electric_mechanism', e => e.server.runCommandSilent('...'))
RYSQuestsEvents.task('mypack:looked_at_boiler', e => { if (/* условие */ true) e.setProgress(1) })
RYSQuestsEvents.reward('mypack:unlock', e => e.player.give('minecraft:diamond'))
```

```json
{ "type": "rysquests:script", "script": "mypack:looked_at_boiler", "count": 1, "title": "Посмотреть на бойлер" }
{ "type": "rysquests:script", "script": "mypack:unlock" }
```

`task` вызывается примерно раз в секунду, пока квест открыт: держите обработчик дешёвым. Число, которое скрипт копит сам, удобнее отдать счётчику (`RYSQuests.addCounter`), чем держать своё хранилище и опрашивать.

## Карта семьи (RYSMap)

С 0.2.9 книга сама кладёт на карту слой «Цели квестов» (`rysquests:goals`, контракты RYSCore `map.MapApi` и `world.Labels`), ничего настраивать не нужно. Место цели берётся из задачи `rysquests:visit` с `pos` (центр шара или середина коробки с `size`, без `dimension` это верхний мир). Метка видна, пока квест открыт и место ещё не посещено; у панели метки кнопки «Открыть квест» и «Сохранить точкой», поиск окна карты ищет по именам квестов. Подпись в мире только у закреплённого квеста. В книге у такой задачи кнопка «На карте». Без RYSMap ничего этого нет.

## Совместимость

- В пакете `api` только добавляем, пока мод в 0.x: подписи не убираются и не меняются.
- Контракт ядра `quest.QuestsApi` предварительный (`@Preview`, до RYSQuests 1.0): правки записываются в CHANGELOG ядра.
- Кодеки данных обратно совместимы; поломки сопровождаются миграцией и записью в `02-data-format.md`. Сохранение без ключа `counters` (до 0.2.25) читается как «счётчиков нет».
