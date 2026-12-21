"use client";
import { createContext, useContext } from "react";
import { dictionaries, type Dict, type Locale } from "./config";

const I18nContext = createContext<Dict>(dictionaries.ar);

export function I18nProvider({ locale, children }: { locale: Locale; children: React.ReactNode }) {
  return <I18nContext.Provider value={dictionaries[locale]}>{children}</I18nContext.Provider>;
}

export function useDict(): Dict {
  return useContext(I18nContext);
}
