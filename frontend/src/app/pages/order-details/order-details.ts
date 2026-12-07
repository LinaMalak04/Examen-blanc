import { Component, inject, OnInit, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ApiService, Customer, errorMessage, Order, Product, STATUS_COLORS, STATUS_LABELS, StoredEvent } from '../../services/api.service';
import { SecurityService } from '../../services/security.service';

@Component({
  selector: 'app-order-details',
  imports: [DatePipe, DecimalPipe, RouterLink],
  template: `
    <a routerLink="/orders" class="btn btn-link px-0">&larr; Commandes</a>
    @if (error()) { <div class="alert alert-danger">{{ error() }}</div> }
    @if (order(); as o) {
      <h3>Commande <small class="text-muted">{{ o.id }}</small> <span class="badge bg-{{ colors[o.status] }} fs-6">{{ labels[o.status] }}</span></h3>
      <div class="row">
        <div class="col-lg-7">
          <dl class="row">
            <dt class="col-sm-4">Client</dt><dd class="col-sm-8">{{ customer()?.name }} <span class="text-muted">({{ customer()?.email }})</span></dd>
            <dt class="col-sm-4">Date de commande</dt><dd class="col-sm-8">{{ o.orderDate | date: 'dd/MM/yyyy HH:mm:ss' }}</dd>
            <dt class="col-sm-4">Livraison</dt><dd class="col-sm-8">{{ o.deliveryDate | date: 'dd/MM/yyyy' }}, {{ o.deliveryAddress }}</dd>
            @if (o.statusReason) { <dt class="col-sm-4">Motif du statut</dt><dd class="col-sm-8">{{ o.statusReason }}</dd> }
          </dl>
          <table class="table bg-white">
            <thead><tr><th>Produit</th><th class="text-end">Qté</th><th class="text-end">Prix unitaire</th><th class="text-end">Remise</th><th class="text-end">Montant</th></tr></thead>
            <tbody>
              @for (l of o.lines; track l.id) {
                <tr><td>{{ productName(l.productId) }}</td><td class="text-end">{{ l.quantity }}</td>
                  <td class="text-end">{{ l.unitPrice | number: '1.2-2' }} DH</td><td class="text-end">{{ l.discount }} %</td>
                  <td class="text-end">{{ l.amount | number: '1.2-2' }} DH</td></tr>
              }
            </tbody>
            <tfoot><tr><th colspan="4" class="text-end">Total</th><th class="text-end">{{ o.total | number: '1.2-2' }} DH</th></tr></tfoot>
          </table>
        </div>
        @if (security.isAdmin()) {
          <div class="col-lg-5">
            <div class="card">
              <div class="card-header"><i class="bi bi-clock-history"></i> Event Store (Axon Server)</div>
              <ul class="list-group list-group-flush small">
                @for (e of events(); track e.sequence) {
                  <li class="list-group-item">
                    <b>#{{ e.sequence }} {{ e.type }}</b>
                    @if (e.payload.status) { &rarr; {{ labels[e.payload.status] || e.payload.status }} }
                    <div class="text-muted">{{ e.timestamp | date: 'dd/MM/yyyy HH:mm:ss.SSS' }} @if (e.payload.reason) { · {{ e.payload.reason }} }</div>
                  </li>
                }
              </ul>
            </div>
          </div>
        }
      </div>
    }
  `
})
export class OrderDetails implements OnInit {
  private readonly api = inject(ApiService);
  private readonly route = inject(ActivatedRoute);
  protected readonly security = inject(SecurityService);
  protected readonly order = signal<Order | null>(null);
  protected readonly customer = signal<Customer | null>(null);
  protected readonly events = signal<StoredEvent[]>([]);
  protected readonly error = signal('');
  protected readonly labels: Record<string, string> = STATUS_LABELS;
  protected readonly colors = STATUS_COLORS;
  private products = new Map<string, Product>();

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id')!;
    forkJoin({ order: this.api.order(id), products: this.api.products(), customers: this.api.customers() }).subscribe({
      next: ({ order, products, customers }) => {
        this.products = new Map(products.map(p => [p.id, p]));
        this.customer.set(customers.find(c => c.id === order.customerId) ?? null);
        this.order.set(order);
      },
      error: e => this.error.set(errorMessage(e))
    });
    if (this.security.isAdmin()) this.api.events('orders', id).subscribe(ev => this.events.set(ev));
  }

  productName(id: string): string { return this.products.get(id)?.name ?? id; }
}
