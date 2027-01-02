import { DatePipe } from '@angular/common';
import { Component, computed, effect, input, output } from '@angular/core';

const ICONS = {
  chat: 'M4 5h16v11H9l-5 4z',
  tools: 'M4 8h9M17 8h3M4 16h3M11 16h9M15 5.5v5M9 13.5v5',
  shield: 'M12 3l7 3v5c0 4.5-3 8-7 10-4-2-7-5.5-7-10V6zM9 12l2 2 4-4',
  list: 'M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01',
  check: 'M5 12.5l4.5 4.5L19 7.5',
  inbox: 'M4 13l3-8h10l3 8v6H4zM4 13h5l1.5 3h3L15 13h5',
  book: 'M5 4h11a3 3 0 0 1 3 3v13H8a3 3 0 0 1-3-3zM5 17a3 3 0 0 1 3-3h11',
  exit: 'M10 4H5v16h5M14 8l4 4-4 4M18 12H9',
  close: 'M6 6l12 12M18 6L6 18',
  arrow: 'M5 12h14M13 6l6 6-6 6',
  back: 'M19 12H5M11 6l-6 6 6 6',
  refresh: 'M20 11a8 8 0 1 0-2 6M20 5v6h-6',
  alert: 'M12 4l9 16H3zM12 10v4M12 17h.01',
  plus: 'M12 5v14M5 12h14',
  search: 'M11 4a7 7 0 1 1 0 14 7 7 0 0 1 0-14M16 16l4.5 4.5',
} as const;
export type IconName = keyof typeof ICONS;

/** Dibujo decorativo: el texto que lo acompaña dice lo mismo. */
@Component({
  selector: 'app-icon',
  standalone: true,
  template: `<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path [attr.d]="path()" /></svg>`,
})
export class IconComponent {
  readonly name = input.required<IconName>();
  readonly path = computed(() => ICONS[this.name()]);
}

export interface Notice { text: string; bad?: boolean; }

/** Aviso flotante: se ve aunque la fila que se guardó esté al final de la página. Los errores no se cierran solos. */
@Component({
  selector: 'app-notice',
  standalone: true,
  imports: [IconComponent],
  template: `
    <div class="toast" [class.on]="value()" [class.bad]="value()?.bad">
      @if (value(); as v) { <app-icon [name]="v.bad ? 'alert' : 'check'" /> }
      <p role="status">{{ value()?.text }}</p>
      @if (value()) { <button type="button" class="ghost" aria-label="Cerrar aviso" (click)="closed.emit()"><app-icon name="close" /></button> }
    </div>`,
})
export class NoticeComponent {
  readonly value = input.required<Notice | null>();
  readonly closed = output<void>();

  constructor() {
    effect(cleanup => {
      const notice = this.value();
      if (!notice || notice.bad) return;
      const timer = setTimeout(() => this.closed.emit(), 7000);
      cleanup(() => clearTimeout(timer));
    });
  }
}

/** Mientras llegan los datos, o si no llegaron. */
@Component({
  selector: 'app-loading',
  standalone: true,
  imports: [IconComponent],
  template: `
    @if (error()) {
      <div class="empty"><app-icon name="alert" /><p role="alert">{{ error() }}</p>
        <button type="button" class="secondary" (click)="retry.emit()">Reintentar</button></div>
    } @else {
      <div class="skeleton" role="progressbar" aria-label="Cargando"><i></i><i></i><i></i><i></i></div>
    }`,
})
export class LoadingComponent {
  readonly error = input('');
  readonly retry = output<void>();
}

/** Última celda de una fila editable: quién la cambió o, si hay algo sin guardar, los botones. */
@Component({
  selector: 'app-save',
  standalone: true,
  imports: [DatePipe],
  template: `
    @if (dirty()) {
      <span class="save">
        <button type="button" [disabled]="busy() || invalid()" [attr.aria-label]="'Guardar ' + label()" (click)="save.emit()">Guardar</button>
        <button type="button" class="ghost" [disabled]="busy()" [attr.aria-label]="'Deshacer ' + label()" (click)="undo.emit()">Deshacer</button>
      </span>
    } @else if (by() === 'flyway') { <small>Valor inicial</small> }
    @else { <small>{{ by() }}, {{ at() | date: 'dd/MM HH:mm' }}</small> }`,
})
export class SaveComponent {
  readonly dirty = input.required<boolean>();
  readonly invalid = input(false);
  readonly busy = input(false);
  readonly label = input.required<string>();
  readonly by = input.required<string>();
  readonly at = input.required<string>();
  readonly save = output<void>();
  readonly undo = output<void>();
}

/** Una fila editable y su último valor guardado. */
export class Draft<T extends { updatedBy: string; updatedAt: string }> {
  private saved: T;
  busy = false;

  constructor(readonly value: T) { this.saved = { ...value }; }

  get dirty() { return (Object.keys(this.saved) as (keyof T)[]).some(key => this.saved[key] !== this.value[key]); }
  undo() { Object.assign(this.value, this.saved); }

  /** Guarda lo que se envió: si la persona siguió escribiendo mientras tanto, eso queda como cambio pendiente. */
  commit(sent: T, by: string) {
    Object.assign(this.value, { updatedBy: by, updatedAt: new Date().toISOString() });
    this.saved = { ...sent, updatedBy: this.value.updatedBy, updatedAt: this.value.updatedAt };
  }
}
