import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { NgxEchartsDirective } from 'ngx-echarts';
import type { EChartsCoreOption } from 'echarts/core';
import { ThemeService } from '../core/ui/theme.service';

export type ChartKind = 'line' | 'bar' | 'hbar' | 'funnel' | 'radar';
export interface ChartDatum { label: string; value: number; }

/**
 * One wrapper around Apache ECharts for the whole app. It reads colors from the CSS design tokens,
 * so charts follow light/dark mode. Single-series charts use one hue (no rainbow), recessive grid,
 * thin marks, and always have a tooltip. A visually-hidden table gives screen readers the data.
 */
@Component({
  selector: 'sf-chart',
  imports: [NgxEchartsDirective],
  template: `
    <div echarts [options]="options()" [style.height.px]="height()" class="chart" role="img" [attr.aria-label]="ariaLabel()"></div>
    <table class="sr-only"><caption>{{ ariaLabel() }}</caption>
      <tbody>@for (d of data(); track d.label) { <tr><th>{{ d.label }}</th><td>{{ d.value }}</td></tr> }</tbody>
    </table>
  `,
  styles: `.chart { width: 100%; }`,
})
export class ChartComponent {
  private readonly theme = inject(ThemeService);
  readonly kind = input<ChartKind>('bar');
  readonly data = input.required<ChartDatum[]>();
  readonly height = input(220);
  readonly ariaLabel = input('Chart');
  readonly max = input<number | undefined>();
  readonly unit = input('');

  private readonly tick = signal(0);

  constructor() {
    // Re-read CSS variables when the theme changes.
    effect(() => { this.theme.theme(); queueMicrotask(() => this.tick.update((t) => t + 1)); });
  }

  protected readonly options = computed<EChartsCoreOption>(() => {
    this.tick();
    const css = getComputedStyle(document.documentElement);
    const v = (name: string) => css.getPropertyValue(name).trim();
    const c1 = v('--sf-chart-1'), c2 = v('--sf-chart-2'), grid = v('--sf-chart-grid'), ink2 = v('--sf-ink-3'), ink = v('--sf-ink'), surface = v('--sf-surface');
    const labels = this.data().map((d) => d.label);
    const values = this.data().map((d) => d.value);
    const unit = this.unit();
    const tooltip = { trigger: this.kind() === 'line' || this.kind() === 'bar' || this.kind() === 'hbar' ? 'axis' : 'item',
      backgroundColor: surface, borderColor: grid, textStyle: { color: ink, fontFamily: 'Inter' }, valueFormatter: (x: number) => `${x}${unit}` };
    const base = { textStyle: { fontFamily: 'Inter', color: ink2 }, animationDuration: 600, tooltip };
    const axisCommon = { axisLine: { show: false }, axisTick: { show: false }, axisLabel: { color: ink2, fontSize: 11 } };
    const splitLine = { lineStyle: { color: grid, type: 'dashed' } };

    switch (this.kind()) {
      case 'line':
        return { ...base, grid: { left: 8, right: 24, top: 16, bottom: 4, containLabel: true },
          xAxis: { type: 'category', data: labels, boundaryGap: false, ...axisCommon },
          yAxis: { type: 'value', minInterval: 1, splitLine, ...axisCommon },
          series: [{ type: 'line', data: values, smooth: 0.35, symbol: 'circle', symbolSize: 8, showSymbol: false,
            lineStyle: { width: 2, color: c1 }, itemStyle: { color: c1, borderColor: surface, borderWidth: 2 },
            areaStyle: { color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: c1 + '33' }, { offset: 1, color: c1 + '00' }] } } }] };
      case 'bar':
        return { ...base, grid: { left: 8, right: 8, top: 16, bottom: 4, containLabel: true },
          xAxis: { type: 'category', data: labels, ...axisCommon },
          yAxis: { type: 'value', minInterval: 1, splitLine, ...axisCommon },
          series: [{ type: 'bar', data: values, barMaxWidth: 26, itemStyle: { color: c1, borderRadius: [4, 4, 0, 0] } }] };
      case 'hbar':
        return { ...base, grid: { left: 8, right: 40, top: 4, bottom: 4, containLabel: true },
          yAxis: { type: 'category', data: [...labels].reverse(), ...axisCommon, axisLabel: { color: ink, fontSize: 12 } },
          xAxis: { type: 'value', max: this.max(), splitLine, ...axisCommon, axisLabel: { show: false } },
          series: [{ type: 'bar', data: [...values].reverse(), barMaxWidth: 14, itemStyle: { color: c1, borderRadius: [0, 4, 4, 0] },
            label: { show: true, position: 'right', color: ink, fontSize: 11, formatter: `{c}${unit}` } }] };
      case 'funnel':
        return { ...base, series: [{ type: 'funnel', left: 0, right: '22%', top: 4, bottom: 4, sort: 'none', gap: 2, minSize: '12%',
          label: { show: true, position: 'right', color: ink, formatter: '{b}  {c}' }, labelLine: { show: true, lineStyle: { color: grid } },
          itemStyle: { borderColor: surface, borderWidth: 0 },
          data: this.data().map((d, i) => ({ name: d.label, value: d.value, itemStyle: { color: c1, opacity: 1 - i * 0.15 } })) }] };
      case 'radar':
        return { ...base, radar: { indicator: labels.map((l) => ({ name: l, max: this.max() ?? 100 })), radius: '66%',
            axisName: { color: ink2, fontSize: 11 }, splitLine: { lineStyle: { color: grid } }, splitArea: { show: false }, axisLine: { lineStyle: { color: grid } } },
          series: [{ type: 'radar', data: [{ value: values, name: 'Profile' }], symbolSize: 6,
            lineStyle: { width: 2, color: c2 }, itemStyle: { color: c2 }, areaStyle: { color: c2 + '33' } }] };
    }
  });
}
