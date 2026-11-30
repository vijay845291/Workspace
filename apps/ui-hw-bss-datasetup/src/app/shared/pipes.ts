import { Pipe, PipeTransform } from '@angular/core';
import { formatDate } from '../core/labels';

@Pipe({ name: 'day' })
export class DayPipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    return formatDate(value);
  }
}
