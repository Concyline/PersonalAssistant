import {
  localDateKey,
  localDateTimeToUtc,
  localTimeLabel,
  nowIso,
} from "./time";

export interface VoiceSchedule {
  title: string;
  dateKey: string | null;
  time: string | null;
  isoUtc: string | null;
  ambiguousTime: boolean;
}

const MONTHS: Record<string, number> = {
  janeiro: 1,
  fevereiro: 2,
  março: 3,
  marco: 3,
  abril: 4,
  maio: 5,
  junho: 6,
  julho: 7,
  agosto: 8,
  setembro: 9,
  outubro: 10,
  novembro: 11,
  dezembro: 12,
};

const WEEKDAYS: Record<string, number> = {
  domingo: 0,
  segunda: 1,
  terça: 2,
  terca: 2,
  quarta: 3,
  quinta: 4,
  sexta: 5,
  sábado: 6,
  sabado: 6,
};

function pad(value: number): string {
  return String(value).padStart(2, "0");
}

function todayKey(): string {
  return localDateKey(nowIso());
}

function addDays(dateKey: string, days: number): string {
  const date = new Date(`${dateKey}T12:00:00-03:00`);
  date.setUTCDate(date.getUTCDate() + days);
  return localDateKey(date.toISOString());
}

function weekdayOf(dateKey: string): number {
  return new Date(`${dateKey}T12:00:00-03:00`).getUTCDay();
}

function nextWeekday(dateKey: string, target: number): string {
  const delta = (target - weekdayOf(dateKey) + 7) % 7;
  return addDays(dateKey, delta);
}

function buildDateKey(
  year: number,
  month: number,
  day: number,
): string | null {
  const candidate = `${year}-${pad(month)}-${pad(day)}`;
  const date = new Date(`${candidate}T12:00:00-03:00`);

  if (
    date.getUTCFullYear() !== year ||
    date.getUTCMonth() !== month - 1 ||
    date.getUTCDate() !== day
  ) {
    return null;
  }

  return candidate;
}

function dateKeyForDay(day: number): string | null {
  const today = todayKey();
  const [year, month] = today.split("-").map(Number);
  const current = buildDateKey(year, month, day);

  if (current && current >= today) return current;

  const nextMonth = month === 12 ? 1 : month + 1;
  const nextYear = month === 12 ? year + 1 : year;
  return buildDateKey(nextYear, nextMonth, day);
}

function dateKeyForMonthDay(day: number, month: number): string | null {
  const today = todayKey();
  const year = Number(today.slice(0, 4));
  const current = buildDateKey(year, month, day);

  if (current && current >= today) return current;
  return buildDateKey(year + 1, month, day);
}

function normalizeTime(
  hour: number,
  minute: number,
  period: string | null,
): string | null {
  if (!Number.isInteger(hour) || !Number.isInteger(minute)) return null;
  if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return null;

  let normalized = hour;
  if ((period === "tarde" || period === "noite") && normalized < 12) {
    normalized += 12;
  }

  return `${pad(normalized)}:${pad(minute)}`;
}

function cleanTitle(value: string): string {
  return value
    .replace(/(?:^|\s)(?:às|as)(?=\s|$)/gi, " ")
    .replace(/\s+/g, " ")
    .replace(/^(?:(?:de|para|que|na|no|em|às|as|a)\s+)+/i, "")
    .replace(/(?:\s+(?:de|para|que|na|no|em|às|as|a))+\s*$/i, "")
    .replace(/[,\s]+$/g, "")
    .trim();
}

export function parseVoiceSchedule(input: string): VoiceSchedule {
  const text = input.toLowerCase().replace(/\s+/g, " ").trim();
  let title = input.trim();
  let dateKey: string | null = null;
  let dateSource:
    | "today"
    | "tomorrow"
    | "weekday"
    | "day"
    | "month"
    | "relative"
    | "inferred"
    | null = null;
  let time: string | null = null;
  let ambiguousTime = false;

  const strip = (pattern: RegExp): void => {
    title = title.replace(pattern, " ");
  };

  const relativeDays = text.match(/daqui a (\d{1,3}) dias?/);
  const relativeHours = text.match(/daqui a (\d{1,2}) horas?/);
  const relativeMinutes = text.match(/daqui a (\d{1,3}) minutos?/);
  const monthMatch = text.match(
    /(?:\bdia\s+)?(\d{1,2})\s+de\s+(janeiro|fevereiro|mar[cç]o|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro)\b/,
  );
  const weekdayMatch = text.match(
    /\b(domingo|segunda|ter[cç]a|quarta|quinta|sexta|s[áa]bado)(?:-feira)?\b/,
  );
  const dayMatch = text.match(/\bdia\s+(\d{1,2})\b/);

  if (relativeDays) {
    dateKey = addDays(todayKey(), Number(relativeDays[1]));
    dateSource = "relative";
    strip(/daqui a \d{1,3} dias?/i);
  } else if (/depois de amanh[ãa]/.test(text)) {
    dateKey = addDays(todayKey(), 2);
    dateSource = "relative";
    strip(/(?:^|\s)depois de amanh[ãa](?=\s|$)/i);
  } else if (/amanh[ãa]/.test(text)) {
    dateKey = addDays(todayKey(), 1);
    dateSource = "tomorrow";
    strip(/(?:^|\s)amanh[ãa](?=\s|$)/i);
  } else if (/\bhoje\b/.test(text)) {
    dateKey = todayKey();
    dateSource = "today";
    strip(/\bhoje\b/i);
  } else if (monthMatch) {
    dateKey = dateKeyForMonthDay(
      Number(monthMatch[1]),
      MONTHS[monthMatch[2]],
    );
    dateSource = "month";
    strip(
      /(?:\bdia\s+)?\d{1,2}\s+de\s+(?:janeiro|fevereiro|mar[cç]o|abril|maio|junho|julho|agosto|setembro|outubro|novembro|dezembro)\b/i,
    );
  } else if (weekdayMatch) {
    dateKey = nextWeekday(todayKey(), WEEKDAYS[weekdayMatch[1]]);
    dateSource = "weekday";
    strip(
      /\b(domingo|segunda|ter[cç]a|quarta|quinta|sexta|s[áa]bado)(?:-feira)?\b/i,
    );
  } else if (dayMatch) {
    dateKey = dateKeyForDay(Number(dayMatch[1]));
    dateSource = "day";
    strip(/\bdia\s+\d{1,2}\b/i);
  }

  if (relativeMinutes) {
    const at = new Date(Date.now() + Number(relativeMinutes[1]) * 60_000);
    dateKey = localDateKey(at.toISOString());
    time = localTimeLabel(at.toISOString());
    dateSource = "relative";
    strip(/daqui a \d{1,3} minutos?/i);
  } else if (relativeHours) {
    const at = new Date(Date.now() + Number(relativeHours[1]) * 3_600_000);
    dateKey = localDateKey(at.toISOString());
    time = localTimeLabel(at.toISOString());
    dateSource = "relative";
    strip(/daqui a \d{1,2} horas?/i);
  } else {
    const periodMatch = text.match(
      /(?:^|\s)(?:de|da|à|a)\s+(manh[ãa]|tarde|noite)(?=\s|$)/,
    );
    const periodRaw = periodMatch?.[1] ?? null;
    const period = periodRaw === "manha" ? "manhã" : periodRaw;
    let hour: number | null = null;
    let minute = 0;

    if (/\bmeio-dia\b/.test(text)) {
      hour = 12;
      strip(/meio-dia/i);
    } else if (/\bmeia-noite\b/.test(text)) {
      hour = 0;
      strip(/meia-noite/i);
    } else {
      const hourMinute = text.match(/\b(\d{1,2})\s*h\s*(\d{2})\b/);
      if (hourMinute) {
        hour = Number(hourMinute[1]);
        minute = Number(hourMinute[2]);
        strip(/\b\d{1,2}\s*h\s*\d{2}\b/i);
      } else {
        const colon = text.match(/\b(\d{1,2}):(\d{2})\b/);
        if (colon) {
          hour = Number(colon[1]);
          minute = Number(colon[2]);
          strip(/\b\d{1,2}:\d{2}\b/);
        } else {
          const at = text.match(
            /(?:^|\s)(?:às|as|a)\s+(\d{1,2})(?:\s*(?:h|hs|horas?))?(?=\s|$)/,
          );
          if (at) {
            hour = Number(at[1]);
            strip(
              /(?:^|\s)(?:às|as|a)\s+\d{1,2}(?:\s*(?:h|hs|horas?))?(?=\s|$)/i,
            );
          } else {
            const hourOnly = text.match(/\b(\d{1,2})\s*(?:h|hs|horas?)\b/);
            if (hourOnly) {
              hour = Number(hourOnly[1]);
              strip(/\b\d{1,2}\s*(?:h|hs|horas?)\b/i);
            }
          }
        }
      }
    }

    if (hour !== null) {
      ambiguousTime = !period && hour >= 1 && hour <= 11;
      time = normalizeTime(hour, minute, period);
    } else if (period) {
      time =
        period === "manhã" ? "09:00" : period === "tarde" ? "15:00" : "20:00";
    }

    if (period) {
      strip(
        /(?:^|\s)(?:de|da|à|a)\s+(?:manh[ãa]|tarde|noite)(?=\s|$)/i,
      );
    }
  }

  if (!dateKey) {
    if (!time) {
      return {
        title: cleanTitle(title),
        dateKey: null,
        time: null,
        isoUtc: null,
        ambiguousTime: false,
      };
    }

    dateKey = todayKey();
    dateSource = "inferred";
  }

  if (!time) time = "09:00";

  let isoUtc = localDateTimeToUtc(dateKey, time);
  const isPast = new Date(isoUtc).getTime() <= Date.now();

  if (dateSource === "weekday" && isPast) {
    dateKey = addDays(dateKey, 7);
    isoUtc = localDateTimeToUtc(dateKey, time);
  }

  if (dateSource === "inferred" && isPast) {
    dateKey = addDays(dateKey, 1);
    isoUtc = localDateTimeToUtc(dateKey, time);
  }

  return {
    title: cleanTitle(title),
    dateKey,
    time,
    isoUtc,
    ambiguousTime,
  };
}
