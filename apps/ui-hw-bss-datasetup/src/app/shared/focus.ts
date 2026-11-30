import { DestroyRef, ElementRef, afterNextRender, inject } from '@angular/core';

const FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';
const FIELDS = 'input:not([disabled]):not([type="hidden"]):not([type="radio"]), input[type="radio"]:checked:not([disabled]), select:not([disabled]), textarea:not([disabled])';

/**
 * Focus handling of a dialog or drawer (WCAG 2.4.3): on open, focus moves to its first field (or its first button);
 * Tab stays inside it; on close, focus returns to the element that opened it, when that element is still on the page.
 * Call from the component's constructor; pass the returned function to the host's keydown listener.
 */
export function dialogFocus(): (event: KeyboardEvent) => void {
  const host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null;
  afterNextRender(() => {
    const first = host.querySelector<HTMLElement>(`[data-body] :is(${FIELDS})`) ?? host.querySelector<HTMLElement>(FOCUSABLE);
    first?.focus();
  });
  inject(DestroyRef).onDestroy(() => setTimeout(() => { if (opener?.isConnected) opener.focus(); }));
  return (event: KeyboardEvent) => {
    if (event.key !== 'Tab') return;
    const items = [...host.querySelectorAll<HTMLElement>(FOCUSABLE)].filter((e) => e.offsetParent !== null);
    if (!items.length) return;
    const [first, last] = [items[0], items[items.length - 1]];
    if (event.shiftKey && document.activeElement === first) { last.focus(); event.preventDefault(); }
    else if (!event.shiftKey && document.activeElement === last) { first.focus(); event.preventDefault(); }
  };
}
