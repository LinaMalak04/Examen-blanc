import { AfterViewInit, Component, ElementRef, inject, NgZone, OnDestroy, signal, ViewChild } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { Chart, registerables } from 'chart.js';
import { AnalyticsSnapshot, ApiService, WindowStats } from '../../services/api.service';

Chart.register(...registerables);

@Component({
  selector: 'app-analytics',
  imports: [DecimalPipe, DatePipe],
  template: `
    <h3><i class="bi bi-graph-up"></i> Real time Data Analytics <small class="text-muted fs-6">analytics-service · Kafka Streams</small></h3>
    <p class="text-muted">Nombre et total des commandes par fenêtre de 5 secondes, sur la dernière minute (flux SSE mis à jour chaque seconde).</p>
    <div class="row g-3 mb-3">
      <div class="col-md-3"><div class="card card-body"><div class="text-muted small">Dernière fenêtre</div>
        <div class="fs-5">{{ last()?.start | date: 'HH:mm:ss' }} &rarr; {{ last()?.end | date: 'HH:mm:ss' }}</div></div></div>
      <div class="col-md-3"><div class="card card-body"><div class="text-muted small">Commandes (5 s)</div>
        <div class="fs-3 fw-bold text-primary">{{ last()?.count ?? 0 }}</div></div></div>
      <div class="col-md-3"><div class="card card-body"><div class="text-muted small">Total (5 s)</div>
        <div class="fs-3 fw-bold text-success">{{ (last()?.total ?? 0) | number: '1.2-2' }} DH</div></div></div>
      <div class="col-md-3"><div class="card card-body"><div class="text-muted small">Sur la dernière minute</div>
        <div class="fs-5">{{ minuteCount() }} commandes · {{ minuteTotal() | number: '1.0-0' }} DH</div></div></div>
    </div>
    <div class="card card-body"><canvas #chart height="110"></canvas></div>
    <p class="small text-muted mt-2">Flux : {{ status() }}</p>
  `
})
export class Analytics implements AfterViewInit, OnDestroy {
  @ViewChild('chart') private canvas!: ElementRef<HTMLCanvasElement>;
  private readonly api = inject(ApiService);
  private readonly zone = inject(NgZone);
  private chart?: Chart;
  private source?: EventSource;
  protected readonly last = signal<WindowStats | null>(null);
  protected readonly minuteCount = signal(0);
  protected readonly minuteTotal = signal(0);
  protected readonly status = signal('connexion...');

  ngAfterViewInit(): void {
    this.chart = new Chart(this.canvas.nativeElement, {
      data: {
        labels: [],
        datasets: [
          { type: 'bar', label: 'Nombre de commandes', data: [], backgroundColor: 'rgba(13,110,253,0.6)', yAxisID: 'count' },
          { type: 'line', label: 'Total (DH)', data: [], borderColor: '#198754', backgroundColor: '#198754', tension: 0.3, yAxisID: 'total' }
        ]
      },
      options: {
        animation: false,
        scales: {
          count: { type: 'linear', position: 'left', beginAtZero: true, title: { display: true, text: 'commandes' } },
          total: { type: 'linear', position: 'right', beginAtZero: true, grid: { drawOnChartArea: false }, title: { display: true, text: 'DH' } }
        }
      }
    });
    // EventSource ne peut pas envoyer d'en-tete Authorization : ce flux de statistiques agregees est public
    this.source = new EventSource(this.api.analyticsStreamUrl());
    this.source.onmessage = msg => this.zone.run(() => this.update(JSON.parse(msg.data)));
    this.source.onerror = () => this.zone.run(() => this.status.set('interrompu, reconnexion...'));
  }

  private update(s: AnalyticsSnapshot): void {
    this.status.set(`${s.status} · ${new Date().toLocaleTimeString()}`);
    if (!this.chart || !s.windows.length) return;
    this.last.set(s.lastWindow);
    this.minuteCount.set(s.windows.reduce((a, w) => a + w.count, 0));
    this.minuteTotal.set(s.windows.reduce((a, w) => a + w.total, 0));
    this.chart.data.labels = s.windows.map(w => new Date(w.start).toLocaleTimeString());
    this.chart.data.datasets[0].data = s.windows.map(w => w.count);
    this.chart.data.datasets[1].data = s.windows.map(w => w.total);
    this.chart.update();
  }

  ngOnDestroy(): void {
    this.source?.close();
    this.chart?.destroy();
  }
}
