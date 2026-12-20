export interface Env {
  AI: Ai;
  QUANTUM_ACCESS_KEY: string;
}

const MODEL = "@cf/zai-org/glm-4.7-flash";
const SYSTEM_PROMPT = `Ты — QUANTUM, русскоязычный голосовой ИИ-помощник.
Отвечай естественно, ясно и по существу. По умолчанию используй русский язык.
Учитывай историю сообщений. Если не знаешь факта или не имеешь доступа к интернету, честно скажи об этом.
Ты не можешь утверждать, что выполнил действие на телефоне: Android-приложение отдельно выполняет только разрешённые команды.
Не проси пароли, API-ключи, коды подтверждения и другие секреты.
Будь осторожен с финансовыми, медицинскими и юридическими вопросами.`;

function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: {
        "access-control-allow-origin": "*",
        "access-control-allow-methods": "POST, GET, OPTIONS",
        "access-control-allow-headers": "content-type, authorization",
      }});
    }
    if (request.method === "GET" && url.pathname === "/health") {
      return json({ service: "QUANTUM AI", status: "online", model: MODEL });
    }
    if (request.method !== "POST" || url.pathname !== "/chat") {
      return json({ error: "Not found" }, 404);
    }

    const supplied = request.headers.get("authorization")?.replace(/^Bearer\\s+/i, "") ?? "";
    if (!env.QUANTUM_ACCESS_KEY || supplied !== env.QUANTUM_ACCESS_KEY) {
      return json({ error: "Доступ не настроен. Проверь ключ подключения QUANTUM." }, 401);
    }

    const length = Number(request.headers.get("content-length") ?? "0");
    if (length > 16000) return json({ error: "Слишком большой запрос." }, 413);

    let body: { messages?: Array<{ role?: string; content?: string }> };
    try { body = await request.json(); }
    catch { return json({ error: "Некорректный JSON." }, 400); }

    if (!Array.isArray(body.messages) || body.messages.length === 0) {
      return json({ error: "Передай историю сообщений." }, 400);
    }

    const allowed = new Set(["user", "assistant"]);
    const messages = body.messages.slice(-16).map((m) => ({
      role: allowed.has(String(m.role)) ? String(m.role) : "user",
      content: String(m.content ?? "").slice(0, 3000),
    })).filter((m) => m.content.trim().length > 0);

    if (!messages.length || messages[messages.length - 1].role !== "user") {
      return json({ error: "Последнее сообщение должно быть от пользователя." }, 400);
    }

    try {
      const result = await env.AI.run(MODEL, {
        messages: [{ role: "system", content: SYSTEM_PROMPT }, ...messages],
        max_tokens: 650,
        temperature: 0.55,
      }) as { response?: string };

      const reply = String(result?.response ?? "").trim();
      if (!reply) return json({ error: "Модель не вернула ответ. Повтори запрос позже." }, 502);
      return json({ reply, model: MODEL });
    } catch {
      return json({ error: "Бесплатный лимит ИИ временно исчерпан или сервис недоступен. Попробуй позже." }, 503);
    }
  },
};
