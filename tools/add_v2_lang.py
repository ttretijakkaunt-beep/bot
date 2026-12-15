# -*- coding: utf-8 -*-
"""Добавляет ключи Heartstrings v2 в ru_ru.json и en_us.json (в конец, без перезаписи стиля)."""
import json
import io
import os

RU = {
    # Настроение
    "heartstrings.mood.0": "Спокойно",
    "heartstrings.mood.1": "Рада",
    "heartstrings.mood.2": "Грустит",
    "heartstrings.mood.3": "Обижена",
    # Кнопки
    "heartstrings.option.walk": "Погулять вместе",
    "heartstrings.option.quiz": "Флирт-викторина",
    "heartstrings.option.hide": "Поиграть в прятки",
    "heartstrings.option.sethome": "Пригласить домой сюда",
    "heartstrings.option.gohome": "Отправить домой",
    # Обида
    "heartstrings.dialogue.cold": "«Не хочу разговаривать. Подари что-нибудь — тогда, может, и примирюсь.»",
    "heartstrings.dialogue.cold_greet": "«Хмф.» Она отворачивается, но остаётся рядом.",
    # Прогулка
    "heartstrings.walk.start": "«Пойдём погулять? Я буду следовать за тобой пять минут — покажи мне места.»",
    "heartstrings.walk.done": "«Прогулка с {0} удалась: +5 близости!»",
    "heartstrings.walk.timeout": "«Время вышло — но мне было приятно.»",
    "heartstrings.walk.lost": "«Эй, я отстала! Прогулка сорвалась.»",
    # Флирт-викторина: 9 вопросов x 3 ответа
    "heartstrings.quiz.q0": "Что мне больше к лицу?",
    "heartstrings.quiz.q0.a0": "Твоя улыбка",
    "heartstrings.quiz.q0.a1": "Загадочный взгляд",
    "heartstrings.quiz.q0.a2": "Вкусный ужин",
    "heartstrings.quiz.q1": "Куда бы ты пригласил меня на свидание?",
    "heartstrings.quiz.q1.a0": "В глубокую пещеру",
    "heartstrings.quiz.q1.a1": "На вершину горы под закат",
    "heartstrings.quiz.q1.a2": "В библиотеку",
    "heartstrings.quiz.q2": "Что важнее в отношениях?",
    "heartstrings.quiz.q2.a0": "Честность",
    "heartstrings.quiz.q2.a1": "Богатство",
    "heartstrings.quiz.q2.a2": "Молчание",
    "heartstrings.quiz.q3": "Какой неожиданный подарок приятнее всего?",
    "heartstrings.quiz.q3.a0": "Сундук с золотом",
    "heartstrings.quiz.q3.a1": "Нарисованный тобой портрет",
    "heartstrings.quiz.q3.a2": "Обычный камень",
    "heartstrings.quiz.q4": "Что ты почувствуешь, если я опоздаю на целый день?",
    "heartstrings.quiz.q4.a0": "Ничего",
    "heartstrings.quiz.q4.a1": "Обиду",
    "heartstrings.quiz.q4.a2": "Радость",
    "heartstrings.quiz.q5": "Сколько сердец ты готова мне отдать?",
    "heartstrings.quiz.q5.a0": "Ни одного",
    "heartstrings.quiz.q5.a1": "Половину",
    "heartstrings.quiz.q5.a2": "Все до единого",
    "heartstrings.quiz.q6": "Кто лучше готовит?",
    "heartstrings.quiz.q6.a0": "Я",
    "heartstrings.quiz.q6.a1": "Ты",
    "heartstrings.quiz.q6.a2": "Никто не готовит",
    "heartstrings.quiz.q7": "Какой вечер идеален?",
    "heartstrings.quiz.q7.a0": "У костра с историями",
    "heartstrings.quiz.q7.a1": "Один в тишине",
    "heartstrings.quiz.q7.a2": "Безумная вечеринка",
    "heartstrings.quiz.q8": "Если бы ты была погодой, какой была бы?",
    "heartstrings.quiz.q8.a0": "Грозой",
    "heartstrings.quiz.q8.a1": "Тёплым дождём",
    "heartstrings.quiz.q8.a2": "Снежной бурей",
    "heartstrings.quiz.done": "«Было весело! Ты хорошо меня знаешь.»",
    "heartstrings.quiz.done_chat": "Викторина с {0}: +{1} близости",
    "heartstrings.quiz.cooldown": "«Сегодня уже отвечала. Приходи завтра!»",
    "heartstrings.quiz.busy": "«Сначала закончи с ней — я подожду.»",
    # Прятки
    "heartstrings.hide.start": "«Раз, два, три... не подглядывай! Я спрячусь где-нибудь рядом.»",
    "heartstrings.hide.found": "{0} нашла тебя: +3 близости",
    "heartstrings.hide.escape": "{0} сбежала — время вышло!",
    # Дневные задания
    "heartstrings.daily.title": "Дневное задание",
    "heartstrings.daily.new": "Новое задание от {0}!",
    "heartstrings.daily.step.talk": "Поговорить с девушкой ({0})",
    "heartstrings.daily.step.collect": "Собрать предметы ({0})",
    "heartstrings.daily.step.kill": "Победить мобов ({0})",
    "heartstrings.daily.step.reach": "Дойти до отметки ({0})",
    "heartstrings.daily.done": "Задание от {0} выполнено: +4 близости!",
    # Дом
    "heartstrings.home.set": "«Дом — это здесь, рядом с тобой. Я буду ждать здесь.»",
    "heartstrings.home.sent": "«Отправляюсь домой. Жди меня!»",
    # Ссора
    "heartstrings.squabble": "Вы поссорились с {0} — поговорите или подарите что-нибудь.",
    # Контекстные реплики
    "heartstrings.ctx.hurt.0": "Ты ранен? Держись, я рядом.",
    "heartstrings.ctx.hurt.1": "Осторожнее! Я не хочу, чтобы тебе было больно.",
    "heartstrings.ctx.hunger.0": "Ты голоден? Съешь что-нибудь, а то упадёшь.",
    "heartstrings.ctx.hunger.1": "Я бы приготовила тебе что-нибудь, если бы была дома.",
    "heartstrings.ctx.rain.0": "Дождь... Постой под навесом со мной.",
    "heartstrings.ctx.rain.1": "Не замокни! Иди ближе.",
    "heartstrings.ctx.thunder.0": "Гром! Держись за меня — я не боюсь, защищу.",
    "heartstrings.ctx.night.0": "Наступает ночь. Не уходи далеко.",
    "heartstrings.ctx.night.1": "Светлячки сегодня яркие. Красиво, правда?",
    # Ворчание и домашние реплики
    "heartstrings.quip.angry.0": "Хмф.",
    "heartstrings.quip.angry.1": "Не сейчас.",
    "heartstrings.quip.angry.2": "Ищи меня, когда извинишься.",
    "heartstrings.quip.home.0": "Дома — тепло. Особенно когда ты рядом.",
    "heartstrings.quip.home.1": "Я прибралась, пока тебя не было. Погляди!",
    "heartstrings.quip.home.2": "Вот тут я и жду тебя каждый день.",
}

EN = {
    "heartstrings.mood.0": "Calm",
    "heartstrings.mood.1": "Happy",
    "heartstrings.mood.2": "Sad",
    "heartstrings.mood.3": "Offended",
    "heartstrings.option.walk": "Take a walk",
    "heartstrings.option.quiz": "Flirty quiz",
    "heartstrings.option.hide": "Play hide-and-seek",
    "heartstrings.option.sethome": "Invite her home here",
    "heartstrings.option.gohome": "Send her home",
    "heartstrings.dialogue.cold": "\u201cI don't want to talk. Bring me a gift \u2014 then maybe I'll forgive you.\u201d",
    "heartstrings.dialogue.cold_greet": "\u201cHmph.\u201d She turns away but stays close.",
    "heartstrings.walk.start": "\u201cLet's take a walk? I'll follow you for five minutes \u2014 show me around.\u201d",
    "heartstrings.walk.done": "\u201cA lovely walk with {0}: +5 affection!\u201d",
    "heartstrings.walk.timeout": "\u201cTime's up \u2014 but I enjoyed it.\u201d",
    "heartstrings.walk.lost": "\u201cHey, I fell behind! The walk is off.\u201d",
    "heartstrings.quiz.q0": "What suits me best?",
    "heartstrings.quiz.q0.a0": "Your smile",
    "heartstrings.quiz.q0.a1": "A mysterious look",
    "heartstrings.quiz.q0.a2": "A good dinner",
    "heartstrings.quiz.q1": "Where would you take me on a date?",
    "heartstrings.quiz.q1.a0": "A deep cave",
    "heartstrings.quiz.q1.a1": "A mountaintop at sunset",
    "heartstrings.quiz.q1.a2": "The library",
    "heartstrings.quiz.q2": "What matters most in a relationship?",
    "heartstrings.quiz.q2.a0": "Honesty",
    "heartstrings.quiz.q2.a1": "Wealth",
    "heartstrings.quiz.q2.a2": "Silence",
    "heartstrings.quiz.q3": "Which surprise gift is nicest?",
    "heartstrings.quiz.q3.a0": "A chest of gold",
    "heartstrings.quiz.q3.a1": "A portrait you drew",
    "heartstrings.quiz.q3.a2": "A regular rock",
    "heartstrings.quiz.q4": "How would you feel if I were a whole day late?",
    "heartstrings.quiz.q4.a0": "Nothing",
    "heartstrings.quiz.q4.a1": "Hurt",
    "heartstrings.quiz.q4.a2": "Joy",
    "heartstrings.quiz.q5": "How many hearts would you give me?",
    "heartstrings.quiz.q5.a0": "Not one",
    "heartstrings.quiz.q5.a1": "Half",
    "heartstrings.quiz.q5.a2": "Every single one",
    "heartstrings.quiz.q6": "Who cooks better?",
    "heartstrings.quiz.q6.a0": "I do",
    "heartstrings.quiz.q6.a1": "You do",
    "heartstrings.quiz.q6.a2": "Nobody cooks",
    "heartstrings.quiz.q7": "What's an ideal evening?",
    "heartstrings.quiz.q7.a0": "By the fire with stories",
    "heartstrings.quiz.q7.a1": "Alone in silence",
    "heartstrings.quiz.q7.a2": "A wild party",
    "heartstrings.quiz.q8": "If you were weather, which would you be?",
    "heartstrings.quiz.q8.a0": "A thunderstorm",
    "heartstrings.quiz.q8.a1": "Warm rain",
    "heartstrings.quiz.q8.a2": "A snowstorm",
    "heartstrings.quiz.done": "\u201cThat was fun! You know me well.\u201d",
    "heartstrings.quiz.done_chat": "Quiz with {0}: +{1} affection",
    "heartstrings.quiz.cooldown": "\u201cI've answered enough today. Come back tomorrow!\u201d",
    "heartstrings.quiz.busy": "\u201cFinish with her first \u2014 I'll wait.\u201d",
    "heartstrings.hide.start": "\u201cOne, two, three... no peeking! I'll hide somewhere nearby.\u201d",
    "heartstrings.hide.found": "{0} found you: +3 affection",
    "heartstrings.hide.escape": "{0} got away \u2014 time's up!",
    "heartstrings.daily.title": "Daily task",
    "heartstrings.daily.new": "New task from {0}!",
    "heartstrings.daily.step.talk": "Talk to your girl ({0})",
    "heartstrings.daily.step.collect": "Collect items ({0})",
    "heartstrings.daily.step.kill": "Defeat mobs ({0})",
    "heartstrings.daily.step.reach": "Reach the spot ({0})",
    "heartstrings.daily.done": "Task from {0} done: +4 affection!",
    "heartstrings.home.set": "\u201cHome is here, with you. I'll wait right here.\u201d",
    "heartstrings.home.sent": "\u201cHeading home. Wait for me!\u201d",
    "heartstrings.squabble": "You had a fight with {0} \u2014 talk it out or bring a gift.",
    "heartstrings.ctx.hurt.0": "You're hurt? Hang in there, I'm here.",
    "heartstrings.ctx.hurt.1": "Careful! I don't want you in pain.",
    "heartstrings.ctx.hunger.0": "Hungry? Eat something before you collapse.",
    "heartstrings.ctx.hunger.1": "I'd cook you something if I were home.",
    "heartstrings.ctx.rain.0": "Rain... Stand under shelter with me.",
    "heartstrings.ctx.rain.1": "Don't get soaked! Come closer.",
    "heartstrings.ctx.thunder.0": "Thunder! Hold on to me \u2014 I'm not afraid, I'll protect you.",
    "heartstrings.ctx.night.0": "Night's falling. Don't go far.",
    "heartstrings.ctx.night.1": "The fireflies are bright tonight. Pretty, right?",
    "heartstrings.quip.angry.0": "Hmph.",
    "heartstrings.quip.angry.1": "Not now.",
    "heartstrings.quip.angry.2": "Come find me when you apologize.",
    "heartstrings.quip.home.0": "Home is warm. Especially with you around.",
    "heartstrings.quip.home.1": "I tidied up while you were away. Take a look!",
    "heartstrings.quip.home.2": "This is where I wait for you every day.",
}


def merge(path, new_keys):
    with io.open(path, encoding="utf-8") as f:
        text = f.read()
    # Проверка: ключи ещё не добавлены
    missing = [k for k in new_keys if json.dumps(k, ensure_ascii=False) not in text]
    stripped = text.rstrip()
    assert stripped.endswith("}"), path
    body = stripped[:-1].rstrip()
    entries = ",\n".join(
        "\t%s: %s" % (json.dumps(k, ensure_ascii=False), json.dumps(v, ensure_ascii=False))
        for k, v in new_keys.items()
        if k in missing
    )
    if not entries:
        print(path, ": уже содержит все ключи")
        return
    if not body.endswith(","):
        # последняя запись без запятой
        new_text = body + ",\n" + entries + "\n}\n"
    else:
        new_text = body + "\n" + entries + "\n}\n"
    with io.open(path, "w", encoding="utf-8") as f:
        f.write(new_text)
    print(path, ": добавлено", len(missing), "ключей")


base = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources",
                    "assets", "heartstrings", "lang")
ru_path = os.path.join(base, "ru_ru.json")
en_path = os.path.join(base, "en_us.json")

merge(ru_path, RU)
merge(en_path, EN)

# Проверка паритета и валидности JSON
with io.open(ru_path, encoding="utf-8") as f:
    ru = json.load(f)
with io.open(en_path, encoding="utf-8") as f:
    en = json.load(f)
only_ru = set(ru) - set(en)
only_en = set(en) - set(ru)
print("ru:", len(ru), "en:", len(en))
if only_ru or only_en:
    print("РАЗНИЦА! только ru:", sorted(only_ru))
    print("только en:", sorted(only_en))
    raise SystemExit(1)
print("Паритет ключей OK")
