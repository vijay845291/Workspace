import { HttpContext, HttpContextToken } from '@angular/common/http';

/** Requests whose failure the caller handles quietly (optional reports that may not exist yet). */
export const SILENT = new HttpContextToken<boolean>(() => false);

/** Requests the user did not start (status polling); they do not show the loading bar. */
export const BACKGROUND = new HttpContextToken<boolean>(() => false);

export const silent = () => new HttpContext().set(SILENT, true);
export const background = () => new HttpContext().set(BACKGROUND, true);
