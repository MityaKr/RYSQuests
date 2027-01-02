# Changelog

Формат: версия, дата, изменения. Первая цифра версии меняется только по явной просьбе автора.

## Unreleased
- Проект инициализирован документами, код не начат.
- M0: проект собирается и запускается на NeoForge 21.1.265, подключены JUnit 5 и dev-загрузка примера книги.
- M0.1: автотест в игре: сам открывает отдельный мир, проходит сценарий, снимает скриншот и выходит.
- M1: книга квестов загружается из датапаков, проверяется и передаётся клиентам; команды `/rysquests reload` и `validate`.
- Первая играбельная версия: прогресс, сдача и награды, экран книги по клавише K, импорт книги и прогресса из FTB Quests (`/rysquests import ftbq`).
- Книга как в макетах: Поток, Карта с автораскладкой, Что дальше, Список, Лента, закрепление и стикеры, поиск, кнопка в панели FTB.
- Миграции прогресса, команды, стадии, лут-таблицы, жидкости, кулдауны повторяемых квестов.
- Рецепты из книги через JEI и RYScope, инструменты разработчика: вкладка Dev, отчёты в JSON и CSV, офлайн-проверка книги на Python.
- Все экраны и стикеры приведены к макетам на RYSCore 1.4: шрифт Inter, рейка глав, колонка чтения с рецептом, воронка в Dev, доска справа сверху.
- Разделы книги и гайды: рейка разделов, библиотека гайдов, страницы с предметами, рецептами и картинками, отметка прочитанного, кнопка «Как это работает» у квеста.
- Кастомные вкладки на шаблонах Матрица, Карточки и Страницы, закрепление способа на HUD, правка файла вкладки с `/rysquests reload`.
- Редактор гайдов и вкладок «Страницы» в игре, в одиночной игре и на сервере: страницы, вставки, картинки из снимков экрана, отмена и повтор, предпросмотр.
- Конструктор вкладок в игре: порядок рейки, новые вкладки из шаблонов, таблица Матрицы и Карточки в режиме правки, просмотр глазами игрока.
- Магазин: валюта на сервере и награда `currency`, покупка и продажа, лимиты на игрока и команду, казна команды, история операций, отчёт о сделках, печатающих деньги.
- Достижения: уровни с наградами, скрытые достижения, редкость по серверу, титулы перед именем, закрепление на экране.
- Команды кошелька, казны, лимитов магазина, титулов и достижений; `RYSQuestsWallet` в KubeJS для зачисления, списания и обмена физических монет.
- Редактор квестов в игре: глава на карте, зависимости перетаскиванием, задачи и награды, автораскладка, правка JSON, подсветка внешних изменений.
- Импорт прогресса FTB Quests учитывает, кто из отряда уже забрал награду.
- Страницы показывают настоящие рецепты JEI, включая машины Create, и открывают размышления Ponder.
- 3D-структуры на страницах: вращение, слои, список блоков, голограмма, импорт книг Patchouli.
- Тихий звук при получении награды, покупке и продаже, крупные значки в матрице, цвета медалей одинаковы во всех темах, кнопка выхода из Dev.
- Награды на выбор: кнопка просит выбрать награду, «Забрать всё» выдаёт остальное и открывает квест с выбором. Клик по главе больше не перехватывает квест на карте.
- Книга рисуется быстрее, текст на отдалённой карте не расплывается (RYSCore 1.7.1).
- Квесты в строке «требует» под названием квеста стали ссылками на эти квесты.
- История переходов: Backspace и кнопка со стрелкой на странице гайда возвращают туда, откуда пришёл.
- Закреплённые квесты отмечены булавкой на карте, кнопка закрепления с булавкой, переключатель карты подписан глаголом.
- Карта главы: подглавы раскладываются блоками выше и ниже главного пути, длинные столбцы переносятся, глава стоит по центру, подписи рамок не уходят под квесты, список глав прокручивается перетаскиванием.
- Награды в карточке квеста переносятся на новый ряд, опыт показан пузырьком, кнопка «Забрать» не перекрывается.
- Ссылки на квесты других глав на карте, задача на опыт и задача на крафт, импорт ссылок и этих задач из FTB Quests.
- Квесты после повторяемого не закрываются между раундами, награды команды в повторяемых квестах не теряются в следующем раунде.
- Награды-команды и таблицы добычи видны и забираются с карты, жидкость и опыт сдаются кнопкой, «Сдать всё готовое» сообщает итог.
- Книга работает быстрее: текст не раскладывается заново каждый кадр, счётчики и подписи считаются только при изменениях.
- Обрезанные названия показывают полный текст при наведении.
- Импорт из FTB Quests переносит команды, таблицы добычи, стадии, достижения, жидкости, биомы и места; команды понимают подстановки FTB.
- 0.2.1: квест, у которого все задачи уже выполнены, а сам он не засчитан (прогресс, перенесённый из FTB Quests), засчитывается сам при входе и через секунду после открытия; на спирали последняя эпоха вьётся к финалу книги в центре, разделители эпох стоят посередине промежутков; наведение на главу по её настоящей форме, клик по всей ячейке значка; подложка под значками квестов; переключатель «Побочные связи» в легенде карты; полёт к главе без рывка.
- 0.2.3 (черновик): значки предметов на карте больше не сдвигаются и не дрожат относительно своих квестов, когда карту перетаскивают: плитка квеста и её значок ставятся на целые пиксели экрана от одной точки.
  EN (draft): item icons on the map no longer shift or jitter against their quests while the map is dragged: a quest tile and its icon are placed on whole screen pixels from one point.
- 0.2.4 (черновик): выход из команды больше не возвращает награды, которые игрок уже забрал в ней; одна повреждённая запись в сохранении прогресса больше не стирает прогресс остальных.
  EN (draft): leaving a team no longer makes the rewards already taken in it claimable again; one damaged record in the progress save no longer wipes everyone else's progress.
- 0.2.5: повторяемый квест в команде больше не забирает незабранные награды круга у тех, кто не успел: они ждут каждого, пока он их не заберёт, даже когда команда уже на новом круге. Тратить казну команды в магазине теперь может только тот, кому RYSTeams даёт право «Тратить казну команды» (по умолчанию лидер и офицеры).
  EN: a repeatable quest in a team no longer takes away a round's rewards from those who had not claimed them yet: they wait for each player until claimed, even after the team moved on to the next round. Paying from the team treasury in the shop now needs the RYSTeams permission "Spend the team treasury" (leader and officers by default).
- 0.2.6 (черновик): магазин может продавать предметы с особыми свойствами (именем, зачарованием, данными мода), и игрок получает их как есть; карточка и подсказка показывают настоящий предмет. Покупка «1 раз на команду» видна сразу: так и написано на карточке, а после покупки там стоит «куплено командой». Выход из команды, роспуск и повторное вступление больше не дают купить такой товар второй раз.
  EN (draft): the shop can sell items with special properties (a name, an enchantment, a mod's data), and the player gets them as they are; the card and the tooltip show the real item. A purchase "once per team" says so on its card and shows "bought by your team" afterwards. Leaving a team, disbanding it or joining again no longer lets such an item be bought a second time.
- 0.2.7: большое обновление магазина.
  - Трофеи боссов. Товар может ждать победы над боссом: он открывается всей команде после первой победы кого-то из неё, навсегда, и закрытая карточка так и пишет: «победи: Игнис». Победа засчитывается, если последний удар нанёс игрок, а не механизм.
  - Поставки. Дорогой товар можно оплатить частями: предметы сдаются кнопкой «Сдать из инвентаря» в общий счёт команды, карточка показывает, сколько собрано. Когда всё собрано, товар забирает любой участник, и монеты списываются в этот момент (свои или из казны, если есть право). Сданное не уходит из команды вместе с игроком и не засчитывается дважды.
  - Новый блок «Приёмщик». Продаёт всё, что приходит в него по трубам, воронкам и из хоппера, или сдаёт предметы в поставку команды. Берёт только нужное и только недостающее, остальное остаётся в трубе. Монеты идут в свой кошелёк или в казну команды.
  - Новый блок «Выдача». Сам покупает выбранный товар за свои монеты или из казны (нужно право тратить казну) и кладёт его в соседний инвентарь или в свой слот, откуда его забирают трубы. Можно ограничить траты, оставить запас монет на счету, держать в инвентаре не больше заданного числа и включать блок сигналом редстоуна. Монеты списываются, только когда товару есть место.
  - У обоих блоков лампа и строка в окне показывают, работает ли блок. Есть сигнал компаратора и уведомление владельцу, когда блок встал: не чаще раза в минуту, выключается в окне. Открывают и ломают блоки только владелец, его команда и оператор. Блоки крафтятся по умолчанию из ванильных предметов (железо, изумруд, воронка или раздатчик), сборка может заменить рецепт.
  - Для авторов сборок: новые поля сделки `lock_text` (своя строка закрытой карточки) и `delivery` (поставка). Редактор книги умеет всё это: поставку с количествами, открытие после победы над боссом, строку закрытой карточки. При правке товара редактор больше не теряет поля, которых не показывает.
  - Награда эпохи теперь на карте. Когда эпоха пройдена, на её плашке и в строке сайдбара появляется значок, а клик по плашке открывает карточку эпохи: что это за эпоха, какие ветки она открывает, награда и кнопка «Забрать награду». Награда ждёт и на «Сейчас». Кто уже забрал её раньше, второй раз не получит, кто не забрал, ничего не теряет.
  - Страницы «О книге». Название книги слева вверху стало кнопкой: оно открывает страницы о том, как устроена книга, поверх текущей вкладки. Пока ни одна страница не прочитана, на значке горит точка.
  - «Атлас сборки» и «Атлас добычи» теперь видят все игроки во вкладке «Гайды», раньше их видел только оператор.
  - Для авторов сборок: эпоха в `book.json` может назвать квест своей награды (`"quest"`), поле `"about"` задаёт страницы «О книге» (гайд книги или свои страницы).
  EN: a big update of the shop.
  - Boss trophies. A trade can wait for a boss: it opens for the whole team, for good, after the first win over that boss by any member, and its closed card says so: "defeat: Ignis". A win counts when a player, not a machine, lands the last blow.
  - Deliveries. An expensive trade can be paid in parts: items go into one count of the team with "Deliver from inventory", and the card shows how far it has come. Once everything is in, any member takes the goods and the coins are paid then (own coins, or the treasury with the right). What was delivered does not leave with a player and never counts twice.
  - A new block, the Shop Receiver. It sells everything that comes in through pipes, funnels or a hopper, or brings the items into a team delivery. It takes only what is needed and only what is still missing, everything else stays in the pipe. The coins go to your own wallet or to the team treasury.
  - A new block, the Shop Dispenser. It buys the chosen trade by itself with your own coins or from the treasury (needs the right to spend it) and puts the goods into the inventory next to it, or into its own slot for pipes to take. Spending can be limited, a reserve of coins kept on the account, the stock in the inventory capped, and the block switched by redstone. Coins are taken only when there is room for the goods.
  - Both blocks show with a lamp and a line in their window whether they work. They give a comparator signal and tell the owner when they stop: at most once a minute, it can be switched off in the window. Only the owner, their team and an operator can open or break them. Both blocks are crafted by default from vanilla items (iron, an emerald, a hopper or a dispenser), and a modpack can replace the recipe.
  - For pack authors: new trade fields `lock_text` (the closed card's own line) and `delivery`. The book editor handles all of it: deliveries with counts, opening after a boss, the closed card's line. Editing a trade no longer loses the fields the editor does not show.
  - The epoch reward now lives on the map. Once an epoch is passed, its plate and its row in the sidebar get a mark, and a click on the plate opens the epoch's card: what the epoch is about, which branches it opens, the reward and "Claim reward". The reward also waits on "Now". Whoever took it before will not get it twice, and whoever did not loses nothing.
  - About the book. The book's name at the top left is now a button: it opens pages on how the book works over the current tab. Until a page is read, a dot lights on the icon.
  - "Build Atlas" and "Mining Atlas" are now visible to every player in the Guides tab; before, only an operator saw them.
  - For pack authors: an epoch in `book.json` can name the quest of its reward (`"quest"`), and the `"about"` field sets the About pages (a guide of the book or pages of their own).
- 0.2.8 (черновик):
  - Достижения на статистике игры в команде считают всех её участников. Раньше счётчик команды был числом одного лучшего участника, и остальные не могли его сдвинуть: «Парашютист» стоял на 19.7 из 20 км напарника, сколько бы ни падал другой игрок. Теперь падения, прыжки, смерти, пройденные километры и остальная статистика складываются по всей команде, включая тех, кто сейчас не в игре.
  - «Время без смерти» и «время без сна» считаются по одной жизни, как и написано: это самая длинная текущая жизнь среди участников команды, и после смерти счёт начинается заново. Раньше счётчик навсегда запоминал самый долгий прошлый отрезок. Полученные уровни остаются.
  - У закреплённого на экране уровня достижения появилась тонкая полоска прогресса до этого уровня, его цветом: бронза, серебро или золото, как в окне достижений.
  - Ссылки на сайты на страницах гайдов и «О книге» открываются: при наведении ссылка подсвечивается, по клику игра спрашивает, открыть ли её, как в чате. Ссылку можно записать как `[[url:https://…|подпись]]`, как `[подпись](https://…)` или просто адресом.
  - Коллекции в достижениях снова настоящие. В окне достижения видно каждый предмет коллекции: собран он или ещё нет, с подсказкой предмета, а для набора штук написано, сколько нужно держать сразу. Карточка пишет «5 из 8», уровни считают собранные предметы, закреплённый уровень на экране показывает полоску, как у остальных. В команде предмет засчитан, если побывал у кого-то из неё, и отметки не теряются при выходе из команды, как и остальной командный прогресс.
  - Кнопка закрепления в окне достижений больше не обманывает: когда на экране уже закреплено столько, сколько можно, она серая и подсказывает «Закреплено 3 из 3. Открепи одно, чтобы закрепить это». У закреплённого достижения булавка видна прямо на карточке, а кнопка предлагает открепить. Подсказки в книге теперь в стиле её темы, а не фиолетовые ванильные (у предметов подсказка игры осталась).
  - Для авторов сборок: задача достижения `rysquests:collection` со списком предметов, `amount` уровня это число собранных. Отметки из своего скрипта переносятся вызовом `RYSQuests.collect` в KubeJS.
  - Книга в RYScope. В карточке предмета появились категории «Магазин» и «Награды квестов». Если предмет продаётся в магазине книги, сделка стоит в «Источниках»: что получишь, цена или что нужно доставить, сколько уже доставила команда, а у закрытой сделки замок с причиной словами книги и ссылка на квест, который её открывает. Если предмет нужен в цене или в поставке, сделка стоит в «Использованиях». Квест, дающий предмет наградой, тоже стоит в «Источниках». Справа от названия предмета чип «2 квеста»: в каких квестах предмет нужен, в каких даётся, где он в магазине; клик по строке открывает книгу на квесте, кнопка «Открыть в магазине» на сделке. Показано только то, что видно в самой книге: закрытое, но видимое с замком, скрытые квесты, черновики и закрытые стадии не показываются и не считаются. Нужен RYScope 0.2.6.
  - Переезд с FTB Quests сам и без потерь. В сборке с файлом переезда сервер при первом запуске после обновления переносит прогресс FTB Quests в книгу. Выполненное в книге остаётся как есть: из FTB добавляются только квесты, которых в книге у команды ещё нет, повторный запуск ничего не меняет. Команда `/rysquests import progress` и перенос прогресса при импорте книги теперь тоже только добавляют и больше не стирают сделанное после первого переноса. Нужен RYSCore 1.11.
  EN (draft):
  - Achievements on game statistics count every member of a team. Before, a team's counter was the number of its best member alone, and nobody else could move it: "Skydiver" stood at a teammate's 19.7 of 20 km however far another player fell. Now falls, jumps, deaths, distances and every other statistic add up over the whole team, members who are offline included.
  - "Time since death" and "time since rest" count one life, as their text says: the longest current life among the members, starting again after a death. Before, the counter kept the longest past stretch for good. Levels already reached stay.
  - A level of an achievement pinned to the screen has a thin progress bar up to that level, in its color: bronze, silver or gold, as in the achievements window.
  - Web links on the pages of guides and About the book open: a link lights up under the pointer, and a click asks whether to open it, as in chat. A link can be written as `[[url:https://…|label]]`, as `[label](https://…)` or as a bare address.
  - Collections in the achievements are real again. The achievement's window shows every item of a collection: collected or not yet, with the item's tooltip, and for a stack how many have to be held at once. The card says "5 of 8", the levels count the items collected, and a level pinned to the screen shows its bar like the others. In a team an item counts once anyone on it has had it, and the marks are not lost when a player leaves the team, like the rest of the team's progress.
  - The pin button in the achievements window no longer misleads: when as many cards are pinned as the screen allows, it is greyed out and says "3 of 3 pinned. Unpin one to pin this one". A pinned achievement shows the pin right on its card, and the button offers to unpin it. Tooltips in the book now follow its theme instead of vanilla's purple ones (items keep the game's tooltip).
  - For pack authors: the achievement task `rysquests:collection` with a list of items, a level's `amount` being the number collected. Marks kept by a script of your own carry over with `RYSQuests.collect` in KubeJS.
  - The book in RYScope. An item's card has the categories "Shop" and "Quest rewards". When the book's shop sells the item, the offer stands under "Sources": what you get, the price or what has to be delivered, how much the team has delivered, and for a closed offer a lock with the reason in the book's words and a link to the quest that opens it. When the item is part of a price or a delivery, the offer stands under "Uses". A quest that gives the item as a reward is a source too. Right of the item's name a chip says "2 quests": where the item is needed, where it is given, where the shop has it; a click on a row opens the book on the quest, "Open in the shop" opens it on the offer. Only what the book itself shows comes in: closed but visible things with a lock, while hidden quests, drafts and closed stages are neither shown nor counted. Needs RYScope 0.2.6.
  - Moving from FTB Quests by itself and without losses. In a modpack with the move file, the server carries the FTB Quests progress over into the book on its first start after the update. What is done in the book stays as it is: only quests a team has no record of yet come from FTB, and running it again changes nothing. The `/rysquests import progress` command and the progress part of a book import now only add too, and no longer wipe what was done after the first move. Needs RYSCore 1.11.
- 0.2.9 (черновик):
  - Книга на карте RYSMap. У карты появился слой «Цели квестов»: открытый квест, который ведёт в определённое место, стоит там меткой со своим значком и кругом района. Клик по метке открывает панель квеста: глава, задача, награда, кнопки «Открыть квест» и «Сохранить точкой». Поиск на карте находит такие квесты по имени. Над закреплённым квестом в мире висит подпись цели с расстоянием, у остальных подписи нет, чтобы не засорять экран. Посещённое место с карты пропадает. В книге у задачи с местом кнопка «На карте». Без RYSMap всё как раньше.
  - Для авторов сборок: место квеста это задача `rysquests:visit` с координатами `pos` (и `dimension`, `radius` или `size`). Скрипты могут читать прогресс: `RYSQuests.isCompleted(owner, quest)` и `RYSQuests.completed(owner)`. Нужен RYSCore 1.13.
  - Переезд с FTB Quests честнее. Игрок команды FTB, который теперь играет в другой команде (уже состоял в ней до переезда или играет без команды), получает прогресс своей команды FTB и там, где играет; в отчёте переезда об этом строка. Если файл FTB не прочитался, переезд при следующем запуске сервера идёт снова и добирает недостающее, ничего не задваивая. Нужен RYSCore 1.13.1.
  EN (draft):
  - The book on the RYSMap map. The map has a layer "Quest goals": an open quest that sends you to a certain place stands there as a mark with its icon and a circle of the area. A click on the mark opens the quest's panel: chapter, task, reward, and the buttons "Open quest" and "Save as point". The map's search finds such quests by name. A pinned quest has a goal label in the world with its distance; other quests have none, so the screen stays clear. A place you have visited leaves the map. In the book a task with a place has the button "On the map". Without RYSMap nothing changes.
  - For pack authors: a quest's place is a `rysquests:visit` task with the coordinates `pos` (and `dimension`, `radius` or `size`). Scripts can read progress: `RYSQuests.isCompleted(owner, quest)` and `RYSQuests.completed(owner)`. Needs RYSCore 1.13.
  - A fairer move from FTB Quests. A player of an FTB team who now plays in another team (they were in it before the move, or they play alone) also gets their FTB team's progress where they play, with a line in the move's report. When an FTB file cannot be read, the move runs again at the next server start and adds what is missing, without doubling anything. Needs RYSCore 1.13.1.
- 0.2.10 (черновик):
  - Предварительное выполнение. Автор книги может разрешить засчитывать задачи закрытого квеста заранее: для всей книги, для главы или для одного квеста. Тогда собранный предмет, убитый моб, найденное место засчитываются, даже пока квест закрыт. Квест остаётся закрытым, в его панели написано «Условие уже выполнено», а как только он откроется, сразу засчитывается, приходит уведомление, награда ждёт «Забрать». Предметы на сдачу у закрытого квеста не забираются, их сдают после открытия. Без этой настройки всё как раньше.
  - Для авторов сборок: поле `pre_complete` в `book.json`, `_chapter.json` и файле квеста (без поля берётся значение уровнем выше), в редакторе «Предварительное выполнение» в форме главы и квеста. Импорт из FTB Quests переносит `progression_mode`: `flexible` включает.
  EN (draft):
  - Early completion. A book's author can let the tasks of a locked quest count in advance: for the whole book, a chapter or a single quest. An item picked up, a mob killed, a place found then count while the quest is still locked. The quest stays locked, its panel says "Already done", and as soon as it opens it completes, the notice comes and the reward waits for "Claim". Items to hand in are not taken from a locked quest; they are handed in once it opens. Without the setting nothing changes.
  - For pack authors: the field `pre_complete` in `book.json`, `_chapter.json` and a quest's file (absent takes the level above), "Early completion" in the editor's chapter and quest forms. The FTB Quests import carries `progression_mode` over: `flexible` turns it on.
- 0.2.11 (черновик):
  - На «Сейчас» строка команды называет её по имени: «Репка · 3 участника» вместо «Команда · 3 участника», если мод команд дал ей имя.
  - Земля в книге. С RYSClaims квест может просить занять землю («Занять чанков: 16», полоска «занято 9 из 16») и давать её больше: награда «+4 к лимиту земли, +1 к прогрузке» каждому участнику или одна на команду.
  - Для авторов сборок: задача `rysquests:claims` с `count`, награда `rysquests:claim_limit` с `claims`, `force_loaded` и `team_mode`.
  - У «Закрепить квест» и «Свернуть закреплённое» больше нет клавиш по умолчанию: P заодно открывал «Социальные взаимодействия» игры, B рюкзак Sophisticated Backpacks. Закрепляет булавка у квеста в книге, свернуть карточки можно в настройках книги («Свернуть карточки», запоминается). Клавиши можно назначить в «Управлении»; у кого они уже были сохранены, они остаются, пока их не сбросить.
  - Закреплённые квесты по умолчанию стоят чуть ниже, под строками, которые в левом верху пишут другие моды. Вернуть их к краю можно в настройках книги («Высота»).
  - Книга легче для сервера и клиента: статистика (время в игре, шаги) проверяется раз в 5 секунд, изменения команды за тик уходят каждому одним пакетом, книга у клиента не пересчитывается от каждого шага.
  EN (draft):
  - The team line on "Now" names the team: "Turnip · 3 members" instead of "Team · 3 members" when the team mod gives it a name.
  - Land in the book. With RYSClaims a quest can ask to claim land ("Claim chunks: 16", a bar "9 of 16 claimed") and give more of it: a reward "+4 to the land limit, +1 to force loading" for each member or once for the team.
  - For pack authors: the task `rysquests:claims` with `count`, the reward `rysquests:claim_limit` with `claims`, `force_loaded` and `team_mode`.
  - "Pin quest" and "Fold the pinned cards" no longer have default keys: P also opened the game's social interactions, B the backpack of Sophisticated Backpacks. The pin of a quest in the book pins it; the book's settings fold the cards ("Fold the cards", remembered). Keys can be bound in Controls; bindings already saved stay until reset.
  - Pinned quests stand a little lower by default, below the lines other mods write in the top left. The book's settings bring them back to the edge ("Height").
  - The book is lighter on the server and the client: statistics (time played, steps) are checked every 5 seconds, a team's changes in a tick reach each member as one packet, and the client does not recount the book on every step.
- 0.2.12 (черновик):
  - Ядро RYSCore 1.15.1 (было 1.13.1): книга из кода запускается рядом с RYSMap 0.2.x, которому нужно ядро от 1.14 (ночные проверки 19.11). Игрокам ничего не меняет: в сборке загрузчик и так брал старшее ядро.
  - Сценарий `goals`: игрок не падает мимо лагеря.
  EN (draft):
  - RYSCore 1.15.1.
- 0.2.13 (черновик):
  - Закреплённые квесты по умолчанию снова у верхнего края (настройка книги «Высота: У края»). «Ниже» осталось на выбор. У кого настройка уже сохранена, у того она не меняется.
  EN (draft):
  - Pinned quests stand at the top edge again by default (book settings, "Height: At the edge"); "Lower" stays as a choice. A setting already saved is kept.
- 0.2.14 (черновик):
  - Просмотрщик рецептов RYScope переименован в RYSIndex: книга узнаёт его под новым именем, подпись у рецепта в квесте «RYSIndex».
  EN (draft):
  - The recipe viewer RYScope is now called RYSIndex: the book finds it under the new name, and a quest's recipe is signed "RYSIndex".
- 0.2.15 (черновик):
  - Ядро RYSCore 1.17.0. Клавиши закрепления (P) и доски (B) сняты по умолчанию ещё в 0.2.11, но у игравших раньше они оставались в `options.txt`. Теперь ядро один раз снимает их, если там всё ещё прежнее умолчание; своё назначение игрока не трогается.
  - Уведомления книги (ядро 1.17.0) больше не ложатся на миникарту: по умолчанию справа под ней, выезжают сверху.
  EN (draft):
  - RYSCore 1.17.0. Pin (P) and board (B) lost their default keys in 0.2.11, but players who had launched earlier kept them in options.txt. The core now clears them once if they still hold the old default; a key you chose yourself stays.
- 0.2.16 (черновик):
  - Ядро RYSCore 1.17.1 (подписи клавиш и кнопок мыши по языку игры).
  - Отчёт переезда прогресса с FTB Quests идёт ключами языка с английским запасом (`rysquests.migrate.ftbq.*`, en и ru).
  EN (draft):
  - RYSCore 1.17.1. The FTB Quests progress migration report uses lang keys with an English fallback.
- 0.2.17 (черновик):
  - Ядро RYSCore 1.17.2: цифры клавиш у секторов колеса плашками, вкладки колец «Моё | Оператор» больше не наезжают на цифру «1».
  EN (draft):
  - RYSCore 1.17.2: wheel sector keys drawn as key caps, ring tabs no longer overlap the "1".
- 0.2.18 (черновик):
  - Иконка мода (витраж «Роза») в списке модов игры; файл иконки для страницы CurseForge лежит в `docs/icon-400.png`.
  EN (draft):
  - Mod icon (stained-glass "Rose") shown in the in-game mod list; a 400x400 icon for the CurseForge page is in `docs/icon-400.png`.
- 0.2.19 (черновик):
  - Шапка книги в теме Vanilla Refined (замечание автора 24.11): подписи вкладок стоят посередине закладок, а не на их верхней кромке, где светлый текст терялся на светлой шапке. Поиск вместо чёрного поля игры стал светлым полем, вдавленным в шапку, как ячейка, с тёмным текстом; подсказка в кегле подписей и больше не наезжает на клавишу «/». Темы Slate и Glass не изменились.
  - Ядро RYSCore 1.17.3 (поля ввода в теме vanilla в кегле макета).
  EN (draft):
  - The book's header in the Vanilla Refined theme: tab labels sit in the middle of their bookmarks instead of on the top edge, where light text got lost on the light header. Search is a light field pressed into the header like a slot, with dark text, instead of the game's black box; the hint is the size of the labels and no longer runs under the "/" key. Slate and Glass are unchanged. RYSCore 1.17.3.
- 0.2.20 (черновик):
  - Переезд с FTB Quests больше не теряет квесты, которые книга переименовала или слила уже после того, как была составлена таблица id FTB. В RepYS 3.0 так пропадали все достижения из старой «Хроники» (у команды VENIK 17 золотых уровней, у личных записей игроков ещё 5): перенос отбрасывал старое имя раньше, чем книга успевала его переименовать. Теперь старые имена сначала проходят переименования и слияния из `migrations.json`. Нашла симуляция обновления 2.5.6 → 3.0 (24.11).
  EN (draft):
  - The move from FTB Quests no longer loses quests that the book renamed or merged after the FTB id table was made. In RepYS 3.0 this dropped every achievement from the old Chronicle: the old name was thrown away before the book could rename it. Old names now go through the renames and merges of `migrations.json` first.
- 0.2.21 (черновик):
  - Ядро RYSCore 1.18.0: в теме Vanilla Refined подсказки светлые, в цвет окна, вместо почти чёрных с фиолетовой рамкой; у переключателей с вариантами («Тема», «Размер интерфейса») выбранный вариант стоит с равным отступом со всех сторон на любом масштабе.
  - Карточки поверх мира в теме Vanilla Refined по-прежнему светлым текстом на тёмной плашке (берут `hud.fg`).
  EN (draft):
  - RYSCore 1.18.0: tooltips in the Vanilla Refined theme are light, in the window's colours, instead of near-black with a purple border; the selected option of a segmented switch ("Theme", "Interface size") sits with an equal inset on all sides at any scale. The cards over the world in Vanilla Refined keep light text on the dark plate (`hud.fg`).
- 0.2.22 (черновик):
  - Редкость достижения видна в его подробностях: строка под уровнем «есть у 12 % сервера», а после первого уровня «Уровень 3 у 2 % сервера» для высшего полученного; «пока нет ни у кого на сервере», если его ещё никто не получил. Сервер считал редкость и раньше, но окно её не показывало. У секретного достижения строки нет.
  - Документы `docs/07-decisions.md` и `docs/09-sections.md` говорят словами нынешней книги: вкладки «Сейчас», «Карта», «Гайды», «Магазин», «Достижения», редактор внутри книги (ADR-69).
  EN (draft):
  - An achievement's rarity shows in its details: a line under its level, "12 % of the server have it", and after the first level "Level 3: 2 % of the server" for the highest one reached; "nobody on the server has it yet" when no one has. The server counted rarity before, but the window never showed it. A secret achievement has no such line.
- 0.2.24 (черновик, 02.12.2026):
  - Ядро RYSCore больше не вложено в jar мода: теперь это отдельный обязательный мод-библиотека. Положите jar RYSCore (1.18.0 или новее) в `mods` рядом с модом; без него NeoForge при запуске сообщит, что не хватает RYSCore. Больше ничего не менялось.
  EN (draft):
  - The core library is now a separate required mod: RYSCore is no longer bundled in this jar. Put RYSCore (1.18.0 or newer) into `mods` next to this mod; without it NeoForge stops at launch and names the missing mod. Nothing else changed.
- 0.2.25 (черновик, 04.12.2026):
  - Новая задача «счётчик» (`rysquests:counter`): цель N, значение приходит из кода. Моды ставят его через ядро RYSCore, скрипты KubeJS через `RYSQuests.addCounter`, операторы командой `/rysquests counter`. В книге строка «4 из 10» с полосой прогресса; квест, открытый позже, сразу видит накопленное.
  - Значение любой задачи квеста можно выставить, прибавить и прочитать из кода и командой `/rysquests task`.
  - Нужен RYSCore 1.21.0 или новее.
  EN (draft):
  - New "counter" task (`rysquests:counter`): a target N whose value comes from code. Mods set it through the RYSCore library, KubeJS scripts through `RYSQuests.addCounter`, operators with `/rysquests counter`. The book shows "4 of 10" with a progress bar; a quest that opens later sees what was gathered before.
  - The value of any quest task can be set, raised and read from code and with `/rysquests task`.
  - Needs RYSCore 1.21.0 or newer.
- 0.2.26 (черновик, 05.12.2026):
  - Новая ссылка в тексте гайдов и квестов `[[help:id]]`: открывает страницу справки без предмета, «понятие» просмотрщика рецептов (например «Поток» или «Сдвиг» в RYSIndex). Без подписи показывается название страницы. Без просмотрщика ссылка остаётся текстом, проверка гайдов отмечает ссылку на страницу, которой нет.
  - Нужен RYSCore 1.24.0 или новее.
  EN (draft):
  - New link in guide and quest text, `[[help:id]]`: opens a help page without an item, a "concept" of the recipe viewer (such as "Flow" or "Shift" in RYSIndex). Without a label it shows the page title. Without a viewer the link stays plain text; the guide check flags a link to a page that does not exist.
  - Needs RYSCore 1.24.0 or newer.
- 0.2.27 (черновик, 10.12.2026):
  - Своя раскладка карты: форма `authored` в `book.json`. Карту расставляет сборка в `layout.json`, мод только рисует: крупные плитки по списку файла, рамки цехов, названия групп, ленту под главной линией, пунктир стены пролома, зигзаг разлома, ремни и подписи поясов. Без свежего файла карта раскладывается как раньше, сама.
  - Игра не пишет свою раскладку поверх такого файла.
  - Для сборок: подпись файла `gradlew stampLayout -Pbook=<папка rysquests>`, она же проверяет, что в файле есть каждый квест карты.
  EN (draft):
  - Authored map layout: the form `authored` in `book.json`. The pack lays the map out in `layout.json` and the mod only draws it: main tiles from the file's list, workshop frames, group titles, a ribbon under the main line, the dashed wall of a breach, the zigzag of a fault, belts and belt names. Without a fresh file the map is laid out by the mod as before.
  - The game never writes its own layout over such a file.
  - For packs: `gradlew stampLayout -Pbook=<rysquests folder>` signs the file and checks that it holds every quest on the map.
- 0.2.49 (черновик, 02.01.2027):
  - Настройки книги переехали в общее окно «Настройки RYS»: шестерёнка книги открывает его сразу на странице «Книга». Тема, размер, место и звук уведомлений стоят там же, в «Общем». Всё, что ты настраивал, осталось. Нужно ядро RYSCore 1.35.0.
  EN (draft):
  - The book's settings moved to the shared "RYS settings" window: the gear of the book opens it on the "Book" page. The theme, the size, the place and the sound of notices are there too, under "General". Your settings are kept. Needs RYSCore 1.35.0.
- 0.2.48 (черновик, 28.12.2026):
  - Если какой-то мод сборки не загрузился, игра показывает экран с его ошибкой. Раньше она вылетала, и отчёт о вылете указывал на RYSQuests.
  EN (draft):
  - When some mod of the pack fails to load, the game shows the screen with its error. It used to crash, and the report pointed at RYSQuests.
- 0.2.47 (черновик, 25.12.2026):
  - Точка, запятая и скобка рядом со ссылкой больше не уходят на новую строку одни.
  EN (draft):
  - A full stop, a comma or a bracket next to a link no longer moves to a new line alone.
- 0.2.46 (черновик, 25.12.2026):
  - Кто был в чужой команде из `/rysquests team`, при первом входе с RYSTeams получает в свою книгу всё, что команда сделала вместе. Своё тоже остаётся, взятые награды второй раз не выдаются, хозяин команды ничего не теряет.
  EN (draft):
  - Whoever was in someone else's `/rysquests team` gets everything the team did together in their own book on the first join with RYSTeams. What they did themselves stays, rewards already taken are not given again, and the owner of the team loses nothing.
- 0.2.45 (черновик, 25.12.2026):
  - «Сейчас»: в «Можно делать» всегда стоят ближайшие открытые квесты. Если в главе сейчас делать нечего, показаны квесты той же эпохи, потом остальной книги, под ними ссылка на весь список.
  - Глава и её квест с одинаковым именем больше не повторяются рядом: новичок не видит «Андезит» в каждой строке.
  - Название книги в шапке видно целиком, если для него есть место.
  EN (draft):
  - "Now": "Can be done" always lists the nearest open quests. When the chapter has nothing to do right now, quests of the same epoch come first, then the rest of the book, with the link to the whole list below.
  - A chapter and its quest with the same name are no longer said twice side by side: a new player does not read "Andesite" in every line.
  - The book's name in the header is shown whole when there is room for it.
- 0.2.44 (черновик, 25.12.2026):
  - Номер главы на карте не уходит за край книги, если на его месте стоит название эпохи.
  - У задачи-галочки подпись «Прочитай и отметь в книге»: на экране в мире было непонятно, что нажимать.
  EN (draft):
  - A chapter's number no longer leaves the map when an epoch's name stands in its place.
  - A tick-box task says "Read it and tick it in the book": in the world it was unclear what to click.
- 0.2.43 (черновик, 25.12.2026):
  - Перенос на новый UUID: если раньше ты играл один, а под новым ником уже в команде, твои задания войдут в прогресс команды, как при обычном вступлении. Взятые награды второй раз не выдаются, монеты остаются твоими. Показ перед переносом говорит об этом.
  - Награда, которую ты взял, а сборка убрала и потом вернула, остаётся взятой.
  - Копии прогресса лежат в отдельной папке `data/rysquests_copies` мира, старые переезжают туда сами. За один сеанс правки книги делается одна копия, самая ранняя за сутки не вытесняется.
  - Если после переноса игрока что-то сорвалось уже при рассылке, итог больше не говорит, что книга не переехала.
  - Нужен RYSCore 1.34.1 или новее.
  EN (draft):
  - Moving to a new UUID: if you played alone before and the new name is already in a team, your quests join the team's progress, as when you join one yourself. Rewards you took are not given again, and your coins stay yours. The preview says so before anything moves.
  - A reward you took that a pack removed and later brought back is still taken.
  - Copies of the progress lie in a folder of their own, `data/rysquests_copies` of the world, and older ones move there by themselves. One session of editing the book makes one copy, and the earliest of the last day is kept.
  - If something goes wrong only while telling players about a move, the result no longer says the book did not move.
  - Needs RYSCore 1.34.1 or newer.
- 0.2.42 (черновик, 25.12.2026):
  - Когда сборка обновляет книгу и меняет список заданий или наград, твой прогресс остаётся при своих заданиях, а взятые награды не выдаются второй раз.
  - Перед обновлением мода и перед большой правкой книги мир сохраняет копию прогресса рядом с файлом, по три последних.
  - Операторам: `/rysquests wallet orphans` показывает кошельки команд, которых больше нет, и передаёт их команде игрока.
  - Со стоящим RYSTeams команда `/rysquests team` больше не создаёт вторую, невидимую команду. Кто был в такой, при входе узнает, что изменилось.
  - Сменился UUID: книга переезжает вместе с игроком по `/rys player move`. Прогресс, взятые награды, монеты, лимиты и история магазина, титулы, закрепы. Приёмники и раздатчики переходят к новому владельцу сами.
  - Уведомления больше не закрывают правую панель книги.
  - Копия прогресса, которую делает перенос квестов, теперь читается игрой, если положить её на место файла.
  - Нужен RYSCore 1.34.0 или новее.
  EN (draft):
  - When a pack updates its book and changes the list of tasks or rewards, your progress stays with its own tasks, and rewards you took are not given again.
  - Before an update of the mod and before a big change of the book the world keeps a copy of the progress beside the file, the last three of each.
  - For operators: `/rysquests wallet orphans` lists the wallets of teams that are gone and hands them to a player's team.
  - With RYSTeams installed `/rysquests team` no longer makes a second, invisible team. Whoever was in one is told what changed when they join.
  - A changed UUID: the book moves with the player on `/rys player move`. Progress, rewards taken, coins, shop limits and history, titles, pins. Receivers and dispensers go over to the new owner by themselves.
  - Notices no longer cover the panel on the right of the book.
  - The copy of the progress made before quests are migrated can now be read by the game when put in place of the file.
  - Needs RYSCore 1.34.0 or newer.
- 0.2.41 (черновик, 25.12.2026):
  - Повторяемый квест: награду за один и тот же круг ты получаешь один раз, даже если вышел из команды с копией прогресса и вернулся. Незабранные награды прошлых кругов остаются за тобой, как и раньше.
  - Награда «одному на команду» в повторяемом квесте достаётся одному: если её взял тот, кто закрыл круг, остальным она больше не приходит.
  - Редактор книги снова принимает правки, если связь оборвалась во время сохранения. Если сервер не смог прочитать книгу после записи, редактор это скажет.
  - `/rysquests import ftbq` не кладёт вторую книгу поверх готовой: предупредит и покажет команду `/rysquests import ftbq confirm`.
  - Редактор не сохраняет гайд и вкладку, чей id ведёт за пределы папки книги.
  EN (draft):
  - Repeatable quests: you get the reward of one round once, even if you left the team with a copy of its progress and came back. Rewards you have not taken from earlier rounds stay yours, as before.
  - A reward for one of the team in a repeatable quest goes to one player: when whoever ended the round took it, the others no longer get it too.
  - The book editor takes edits again after the connection broke during a save. If the server could not read the book after writing it, the editor says so.
  - `/rysquests import ftbq` no longer puts a second book over a finished one: it warns you and shows the command `/rysquests import ftbq confirm`.
  - The editor refuses to save a guide or a tab whose id leads out of the book's folder.
- 0.2.40 (черновик, 24.12.2026):
  - Предметы квестов больше не просвечивают сквозь мини-карту в углу.
  EN (draft):
  - Quest items no longer show through the minimap in the corner.
- 0.2.39 (черновик, 24.12.2026):
  - Вышел из команды или её распустили: к копии прогресса команды прибавляется всё, что ты сделал до неё. Раньше у вступившего «С нуля» личные квесты снова становились невыполненными.
  - Уходишь «без копии»: твой личный квест остаётся выполненным, даже если награду за него ты взял уже в команде.
  - Слияние команд переносит и казну, а окно слияния заранее говорит, сколько монет перейдёт. Отмена возвращает монеты, кроме уже потраченных, и взятая за эти секунды награда второй раз не выдаётся.
  - Угол карточек квестов выбирается в одном месте, в окне «Расположение на экране». В настройках книги вместо «Где показывать» строка, которая его открывает. Твой прежний выбор «Справа» перенесётся сам, «Высота» осталась в книге.
  EN (draft):
  - When you leave a team or it is disbanded, everything you did before joining is added to the copy of the team's progress. Before, whoever joined with "Keep separate" saw their own quests undone again.
  - Leaving "without a copy" keeps your own quest done, even if you took its reward in the team.
  - Merging teams moves the treasury too, and the merge window says how many coins move. Undoing the merge gives the coins back, except those already spent, and a reward taken in those seconds is not paid twice.
  - The corner of the quest cards is chosen in one place, the "HUD layout" window. In the book's settings a line that opens it replaces "Where to show". Your old choice "Right" moves there by itself, and "Height" stays in the book.
- 0.2.38 (черновик, 24.12.2026):
  - «К моему квесту» и «Показать на карте» прилетают так, что квест стоит посередине свободной части карты, а не под панелью справа.
  - «Список» открывается на главе, где ты сейчас, а с карты на той, что открыта на ней. Выбрал главу сам, она и останется.
  - Книга, открытая из карточки рецепта, по Esc возвращает в то окно, откуда её открыли.
  EN (draft):
  - "To my quest" and "Show on map" land with the quest in the middle of the free part of the map, not under the panel on the right.
  - "List" opens on the chapter you are in now, and from the map on the chapter open there. A chapter you pick yourself stays.
  - The book opened from a recipe card goes back on Esc to the window it was opened from.
- 0.2.37 (черновик, 24.12.2026):
  - Книга везде зовёт на один и тот же квест: «Сейчас», карточка на экране, «ты здесь», «К моему квесту» и «Продолжить» на карте, панель списка и точка в содержании.
  - Номер шага («шаг 2 из 28») растёт в том порядке, в каком ведёт сюжет. В том же порядке стоят список главы и «Можно делать».
  - Карточка главы на карте больше не закрывает квест справа, и сквозь его панель не просвечивают слова карты.
  - Глава из одних побочных квестов показывает их счёт, а не «0 из 0», и отмечается готовой.
  - У квеста без награды нет строки «Награда забрана».
  - Длинное слово в заголовке квеста уменьшается, а не обрезается.
  - Большая машина в квесте помещается в панель вместе с недостающими блоками. Числа стоят внутри ячеек, у «все слои» своя подложка, у «+4» подсказка: что ещё нужно.
  - Книга, открытая из окна машины: Esc возвращает в это окно, клавиша инвентаря закрывает всё.
  - Вехи, пройденные главы и эпохи ждут, пока книга закроется, и не ложатся на открытую страницу.
  - Исправлено: панель квеста в списке прокручивалась дальше своего конца, «Показать на карте» сразу после открытия книги показывало всю карту вместо квеста, длинный текст обрывался посреди строки, названия эпох после смены языка оставались на старом.
  - Обновлять можно в любом порядке: сеть и сохранения прежние.
  EN (draft):
  - The book names one and the same quest everywhere: "Now", the card on the screen, "you are here", "To my quest" and "Continue" on the map, the panel of the list and the dot in the contents.
  - The number of a step ("step 2 of 28") grows in the order the story leads you. The list of a chapter and "Can be done" stand in the same order.
  - A chapter's card on the map no longer covers the quest on the right, and the words of the map no longer show through its panel.
  - A chapter of side quests only counts them instead of saying "0 of 0", and gets its check when they are done.
  - A quest without a reward no longer says "Reward taken".
  - A long word in a quest's title gets smaller instead of being cut.
  - A large machine fits into the quest's panel together with its missing blocks. The numbers stand inside their slots, "all layers" has a plate of its own, and "+4" tells what else is needed.
  - The book opened from a machine's window: Esc goes back to that window, the inventory key closes everything.
  - Milestones, finished chapters and epochs wait for the book to close and no longer lie on an open page.
  - Fixed: the quest panel in the list could be scrolled past its end, "Show on map" right after opening the book showed the whole map instead of the quest, a long text was cut through the middle of a line, and the names of the epochs kept the old language after a change of language.
  - Update in any order: the network and the saves are the same.
- 0.2.36 (черновик, 24.12.2026):
  - Новая задача «Построить»: в квесте видна сама машина, её можно крутить и смотреть по слоям. Рядом сколько блоков уже стоит и чего не хватает. То, что лежит в рюкзаке, приглушено.
  - Построил кто угодно из команды, задача засчиталась сама. Машины, построенные раньше, тоже считаются.
  - «Показать в мире» ведёт к машине или ставит её призрак, «Как сделать» открывает рецепт контроллера.
  - Закреплённая машина показывает на экране «113/144» и до трёх недостающих блоков.
  - Гайды рисуют машины прямо по описанию мода.
  - Закреплённое достижение со временем или расстоянием показывает часы и километры, а не «0/72K».
  - В окне «Закупщика» убрано пустое поле в строке про редстоун.
  - Исправлено: первый щелчок по карточке квеста после входа в игру открывал «Сейчас», а не этот квест.
  - Авторам сборок: задача `rysquests:build`, вставка `[[build:id|подпись]]`, проверка книги знает машины.
  - Нужен RYSCore 1.32 или новее. Обновить надо и сервер, и клиент.
  EN (draft):
  - New "Build" task: the quest shows the machine itself, turn it and look through its layers. Next to it is how many blocks stand already and what is missing. What you carry is dimmed.
  - Anyone on the team builds it and the task counts by itself. Machines built earlier count too.
  - "Show in world" leads to the machine or puts up its ghost, "How to make" opens the recipe of its controller.
  - A pinned machine shows "113/144" and up to three missing blocks on the screen.
  - Guides draw machines straight from the mod's own description.
  - A pinned achievement counted in time or distance shows hours and kilometres instead of "0/72K".
  - The Shop Buyer window no longer has an empty box in the redstone row.
  - Fixed: the first click on a quest card after starting the game opened "Now" instead of that quest.
  - For pack authors: the `rysquests:build` task, the `[[build:id|caption]]` insert, and the book check knows the machines.
  - Needs RYSCore 1.32 or newer. Update both the server and the client.
- 0.2.35 (черновик, 24.12.2026):
  - Блок «Выдача» теперь называется «Закупщик», в пару к «Приёмщику». Поставленные блоки, их настройки и рецепты прежние.
  - Квест с одной задачей не повторяет себя: на кнопке просто «Как сделать», счётчик над единственной задачей убран, на карточке счёт «0/1» стоит рядом с названием.
  - Поставка в магазине: пояснение убрано под значок «i» у слова «Поставка».
  - Достижение показывает прогресс один раз, в строке уровня. О титуле говорит строка того уровня, который его даёт.
  - Счёт везде пишется одинаково: «2/3» в карточках и у предметов, «2 из 3» в строках с текстом.
  - Редактор и первый запуск говорят на «ты», как вся книга.
  - Нужен RYSCore 1.31.1 или новее.
  EN (draft):
  - The Shop Dispenser is now called the Shop Buyer, a pair to the Shop Receiver. Placed blocks, their settings and recipes stay the same.
  - A quest with one task does not repeat itself: the button says just "How to make", the counter above the only task is gone, a card on the screen shows "0/1" next to the title.
  - Deliveries in the shop: the note moved under the "i" next to the word "Delivery".
  - An achievement shows its progress once, in the row of the level. The title is named by the level that gives it.
  - Counts look the same everywhere: "2/3" on cards and next to items, "2 of 3" in lines of text.
  - Needs RYSCore 1.31.1 or newer.
- 0.2.34 (черновик, 24.12.2026):
  - Карточка на экране не говорит одно и то же дважды: когда задание называется так же, как его цель, строка одна, число стоит в ней.
  - «Книга заданий» везде: в подсказке первого входа, на кнопке панели и в настройках клавиш.
  - Для модов: `QuestsApi.storyCard()` ядра 1.31 отвечает, какой шаг сюжета сейчас, видна ли его карточка и куда ведёт указатель.
  EN (draft):
  - A card on the screen no longer says the same thing twice: when a quest is named like its only task, there is one line with the count in it.
  - For mods: `QuestsApi.storyCard()` of RYSCore 1.31 tells the current story step, whether its card is visible and where its pointer leads.
- 0.2.33 (черновик, 24.12.2026):
  - Имена как в игре: Энд, Город Энда. Жидкость считается в «мБ», а не в «мВ».
  - Поставки говорят одним словом: «собрана», «сдать», «сдано». Процент в карточке стоит один раз, подсказка в панели стала короче.
  - «Закрепить на экране» вместо «на HUD», клавиша называется «Свернуть закреплённые квесты».
  EN (draft):
  - Deliveries use one word: hand in. The card shows the percent once and the note in the panel is shorter.
  - The key is now called "Collapse pinned quests".
- 0.2.32 (черновик, 24.12.2026):
  - Книга может сама подсказывать, что делать дальше. Ближайший шаг сюжета висит на экране, выполнил его, и на его месте уже следующий. Твои закреплённые квесты всегда стоят первыми.
  - Не нужна подсказка? Сними её булавкой в книге или крестиком на карточке, когда открыт чат. Сама она не вернётся. Включить обратно: настройки книги, «Подсказывать, что дальше».
  - Квест может показать дорогу: стрелка у края экрана, название места и сколько блоков осталось. Дошёл, и указатель пропал. Место и выключатель в окне «Расположение HUD».
  - Щелчок по карточке при открытом чате открывает книгу на этом квесте.
  - Авторам сборок: список `hud.story` в `book.json` включает подсказку, поле `pointer` квеста даёт место (имя из мода или координаты). В книгах без этих полей ничего не меняется. Другие моды могут открыть книгу на нужном квесте.
  - Исправлено: после смены языка в игре названия задач оставались на прежнем языке.
  - Нужен RYSCore 1.30. Обновить надо и сервер, и клиент.
  EN (draft):
  - The book can now tell you what to do next. The nearest step of the story stays on your screen; finish it and the next one takes its place. Quests you pinned yourself always come first.
  - Don't need the hint? Take it off with the pin in the book or the cross on the card while the chat is open. It will not come back by itself. To turn it on again: book settings, "Show what comes next".
  - A quest can show the way: an arrow at the edge of the screen, the name of the place and how many blocks are left. It goes away once you arrive. Move it or turn it off in the HUD layout window.
  - Click a card while the chat is open to open the book on that quest.
  - For pack authors: the list `hud.story` in `book.json` turns the hint on, and a quest's `pointer` names its place (a name given by a mod, or coordinates). Books without these fields work as before. Other mods can open the book on a quest.
  - Fixed: after switching the language in the game, task names stayed in the old one.
  - Needs RYSCore 1.30. Update both the server and the client.
- 0.2.31 (черновик, 24.12.2026):
  - Книга закрывается клавишей инвентаря (E), как и клавишей Esc: сначала раскрытый список, панель или страница, потом сама книга. В поиске, в редакторе и в имени новой книги буква печатается.
  - Окна приёмника и раздатчика: E сначала закрывает раскрытый список.
  - Нужно ядро RYSCore 1.29.0.
  EN (draft):
  - The inventory key (E) now closes the quest book, just like Esc: an open list, panel or page first, then the book. In the search, the editor and the name of a new book the letter is typed.
  - Receiver and dispenser windows: E closes an open list first.
  - Requires RYSCore 1.29.0.
- 0.2.30 (черновик, 22.12.2026):
  - Исправлено: задача на предмет с компонентами называла его именем голого предмета. Контроллер машины RYSMachines в задаче читался «Контроллер машины», теперь по имени своей машины («Контроллер Трофейной кузни»). Так же теперь называют и показывают предмет иконка квеста, стикер, подсказка «Как сделать», поиск, редактор и уведомление о награде с компонентами.
  EN (draft):
  - Fixed: a task for an item with components named it as the bare item. A RYSMachines machine controller read "Machine controller" in a task, now it reads by its machine ("Trophy Forge controller"). The quest icon, the sticker, the "How to make" hint, the search, the editor and the notice of a reward with components now name and show the item the same way.
- 0.2.29 (черновик, 11.12.2026):
  - Своя раскладка карты: сборка может задать путь каждой дороги внутри главы (`roads` в `layout.json`), и дороги обходят чужие квесты углами, а не пересекаются косыми линиями. Дорогу, которая ничего не добавляет к соседним, можно не рисовать, сама зависимость остаётся.
  - На такой карте внутри главы пунктир к другим главам виден только у выбранного квеста и у того, на который навёл курсор.
  EN (draft):
  - Authored map layout: a pack can give every road inside a chapter its own way (`roads` in `layout.json`), so roads turn corners around other quests instead of crossing at a slant. A road that adds nothing to its neighbours can be left undrawn, the dependency stays.
  - On such a map, inside a chapter, the dashed links to other chapters show only for the selected quest and the one under the pointer.
- 0.2.28 (черновик, 10.12.2026):
  - Своя раскладка карты: полёт к главе показывает её целиком рядом с карточкой главы, даже большую. Названия цехов появляются, когда приближаешь карту.
  - Дороги к главной линии главы идут вдоль неё углом, а не диагоналями через всю главу (строки `buses` в `layout.json`).
  - Исправлено: в небольшом окне полёт к главе ставил её по центру всей карты, и карточка главы закрывала правую часть. Теперь глава встаёт в свободной от карточки части, в любой форме карты.
  EN (draft):
  - Authored map layout: flying to a chapter shows all of it beside the chapter card, a big one too. Workshop titles appear as you zoom in.
  - Roads to a chapter's main line bend and run along it instead of cutting across the chapter (rows `buses` in `layout.json`).
  - Fixed: in a small window flying to a chapter centred it on the whole map and the chapter card covered its right side. Now the chapter lands in the part the card leaves free, in every map form.
