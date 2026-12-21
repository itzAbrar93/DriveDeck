import { fmt } from "@/lib/i18n/config";
import type { TemplateKey } from "./types";

export const DEFAULT_TEMPLATES: Record<TemplateKey, { ar: string; en: string }> = {
  waiting_link: {
    ar: "{business} - {branch}: رقم تذكرتك {ticket}. تابع دورك هنا: {link}",
    en: "{business} - {branch}: your ticket is {ticket}. Follow your turn here: {link}",
  },
  ping: {
    ar: "{business}: حان دورك! التذكرة {ticket}. تفضل إلى الكاونتر. {link}",
    en: "{business}: it's your turn! Ticket {ticket}. Please come to the counter. {link}",
  },
};

export function renderTemplate(body: string, vars: { business: string; branch: string; ticket: string; link: string }) {
  return fmt(body, vars).slice(0, 640);
}
