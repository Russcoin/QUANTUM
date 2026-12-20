# QUANTUM AI — бесплатный сервер

Этот Worker подключает QUANTUM к Cloudflare Workers AI, модель GLM-4.7-Flash.
Секрет модели не хранится в Android APK. Worker использует AI binding Cloudflare.

## Бесплатные лимиты

Workers AI на Free plan включает 10 000 Neurons в сутки; лимиты сбрасываются ежедневно. При исчерпании запросы временно перестанут работать. Сам Cloudflare Workers Free включает 100 000 запросов в день. Лимиты и доступность моделей могут меняться — см. официальные страницы:
- https://developers.cloudflare.com/workers-ai/platform/pricing/
- https://developers.cloudflare.com/workers-ai/platform/limits/
- https://developers.cloudflare.com/workers-ai/models/glm-4.7-flash/

## Развёртывание с телефона

1. Создай бесплатный аккаунт Cloudflare: https://dash.cloudflare.com/sign-up
2. Открой Workers & Pages → Create → Create Worker.
3. После создания открой Worker → Edit code и замени код содержимым файла `src/index.ts` из этого репозитория.
4. В Settings → Bindings добавь Workers AI binding с variable name `AI`.
5. В Settings → Variables and Secrets создай Secret с именем `QUANTUM_ACCESS_KEY`. В качестве значения придумай длинный случайный пароль и сохрани его отдельно.
6. Нажми Deploy. Адрес Worker будет вида `https://quantum-ai.<твой-аккаунт>.workers.dev`.
7. Проверь адрес, открыв `/health`. Для ответа ИИ приложение будет отправлять POST на `/chat` с заголовком `Authorization: Bearer <твой ключ>`.

Не публикуй секрет в GitHub, сообщениях или скриншотах. Не включай платный тариф. В Cloudflare Workers AI на бесплатном тарифе доступен суточный бесплатный лимит; после его исчерпания сервис вернёт сообщение о временной недоступности.

## API

POST /chat
Header: Authorization: Bearer <QUANTUM_ACCESS_KEY>
JSON: { "messages": [{ "role": "user", "content": "Привет" }] }
Response: { "reply": "..." }
