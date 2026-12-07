import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, Customer, errorMessage, NEXT_STATUSES, Order, OrderStatus, Product, STATUS_COLORS, STATUS_LABELS } from '../../services/api.service';
import { SecurityService } from '../../services/security.service';

interface LineForm { productId: string; quantity: number; discount: number; }

@Component({
  selector: 'app-orders',
  imports: [FormsModule, DatePipe, DecimalPipe, RouterLink],
  template: `
    <div class="d-flex justify-content-between align-items-center mb-3">
      <h3 class="mb-0"><i class="bi bi-cart"></i> Commandes <small class="text-muted fs-6">order-service · {{ filtered().length }} commande(s)</small></h3>
      <select class="form-select w-auto" [ngModel]="statusFilter()" (ngModelChange)="statusFilter.set($event); page.set(0)">
        <option value="">Tous les statuts</option>
        @for (s of allStatuses; track s) { <option [value]="s">{{ labels[s] }}</option> }
      </select>
    </div>
    @if (message()) { <div class="alert" [class.alert-danger]="isError()" [class.alert-success]="!isError()">{{ message() }}</div> }
    <div class="row">
      <div class="col-xl-8">
        <table class="table table-hover align-middle bg-white">
          <thead><tr><th>Date</th><th>Client</th><th>Livraison</th><th class="text-end">Total</th><th>Statut</th>@if (security.isAdmin()) {<th>Faire passer à</th>}<th></th></tr></thead>
          <tbody>
            @for (o of pageItems(); track o.id) {
              <tr>
                <td>{{ o.orderDate | date: 'dd/MM/yy HH:mm:ss' }}</td>
                <td>{{ customerName(o.customerId) }}</td>
                <td class="small">{{ o.deliveryDate | date: 'dd/MM/yyyy' }}<br /><span class="text-muted">{{ o.deliveryAddress }}</span></td>
                <td class="text-end">{{ o.total | number: '1.2-2' }} DH</td>
                <td><span class="badge bg-{{ colors[o.status] }}">{{ labels[o.status] }}</span>
                  @if (o.statusReason && o.status === 'ABANDONED') { <div class="small text-danger">{{ o.statusReason }}</div> }</td>
                @if (security.isAdmin()) {
                  <td class="text-nowrap">
                    @for (s of next[o.status]; track s) {
                      <button class="btn btn-sm me-1" [class]="s === 'ABANDONED' ? 'btn btn-sm me-1 btn-outline-danger' : 'btn btn-sm me-1 btn-outline-primary'"
                              (click)="changeStatus(o, s)">{{ labels[s] }}</button>
                    }
                  </td>
                }
                <td><a class="btn btn-sm btn-outline-secondary" [routerLink]="['/orders', o.id]"><i class="bi bi-eye"></i></a></td>
              </tr>
            } @empty { <tr><td colspan="7" class="text-muted">Aucune commande</td></tr> }
          </tbody>
        </table>
        @if (pageCount() > 1) {
          <nav class="d-flex align-items-center gap-2">
            <button class="btn btn-sm btn-outline-secondary" [disabled]="page() === 0" (click)="page.set(page() - 1)">&laquo; Précédent</button>
            <span class="small">Page {{ page() + 1 }} / {{ pageCount() }}</span>
            <button class="btn btn-sm btn-outline-secondary" [disabled]="page() + 1 >= pageCount()" (click)="page.set(page() + 1)">Suivant &raquo;</button>
          </nav>
        }
      </div>
      <div class="col-xl-4">
        <form class="card card-body" (ngSubmit)="create()">
          <h5>Nouvelle commande</h5>
          <label class="form-label small mb-1">Client</label>
          <select class="form-select mb-2" name="customer" [(ngModel)]="customerId">
            <option value="">-- Choisir un client --</option>
            @for (c of customers(); track c.id) { <option [value]="c.id">{{ c.name }}</option> }
          </select>
          <div class="row g-2 mb-2">
            <div class="col-5"><label class="form-label small mb-1">Livraison</label>
              <input class="form-control" type="date" name="deliveryDate" [(ngModel)]="deliveryDate" /></div>
            <div class="col-7"><label class="form-label small mb-1">Adresse (sinon celle du client)</label>
              <input class="form-control" name="address" [(ngModel)]="deliveryAddress" /></div>
          </div>
          <label class="form-label small mb-1">Lignes de commande</label>
          @for (l of lines; track $index) {
            <div class="input-group input-group-sm mb-1">
              <select class="form-select line-product" [name]="'p' + $index" [(ngModel)]="l.productId" style="flex: 3">
                <option value="">Produit</option>
                @for (p of products(); track p.id) { <option [value]="p.id">{{ p.name }} ({{ p.price }} DH, stock {{ p.quantity }})</option> }
              </select>
              <input class="form-control line-quantity" type="number" min="1" [name]="'q' + $index" [(ngModel)]="l.quantity" title="Quantité" />
              <input class="form-control line-discount" type="number" min="0" max="100" [name]="'d' + $index" [(ngModel)]="l.discount" title="Remise %" />
              <span class="input-group-text">%</span>
              <button type="button" class="btn btn-outline-danger" (click)="lines.splice($index, 1)"><i class="bi bi-x"></i></button>
            </div>
          }
          <button type="button" class="btn btn-sm btn-link px-0 mb-2" (click)="addLine()"><i class="bi bi-plus"></i> Ajouter une ligne</button>
          <div class="mb-2 small">Total estimé : <b>{{ estimate() | number: '1.2-2' }} DH</b></div>
          <button class="btn btn-primary" [disabled]="!customerId || !lines.length">Passer la commande</button>
          <div class="form-text">Le stock est réservé par la Saga : la commande passe ensuite à « Activée » ou « Abandonnée ».</div>
        </form>
      </div>
    </div>
  `
})
export class Orders implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly security = inject(SecurityService);
  protected readonly orders = signal<Order[]>([]);
  protected readonly customers = signal<Customer[]>([]);
  protected readonly products = signal<Product[]>([]);
  protected readonly message = signal('');
  protected readonly isError = signal(false);
  protected readonly labels = STATUS_LABELS;
  protected readonly colors = STATUS_COLORS;
  protected readonly next = NEXT_STATUSES;
  protected customerId = '';
  protected deliveryDate = new Date(Date.now() + 3 * 86400000).toISOString().slice(0, 10);
  protected deliveryAddress = '';
  protected lines: LineForm[] = [{ productId: '', quantity: 1, discount: 0 }];
  protected readonly allStatuses = Object.keys(STATUS_LABELS) as OrderStatus[];
  protected readonly statusFilter = signal('');
  protected readonly page = signal(0);
  private readonly pageSize = 10;
  protected readonly filtered = computed(() => this.orders().filter(o => !this.statusFilter() || o.status === this.statusFilter()));
  protected readonly pageCount = computed(() => Math.ceil(this.filtered().length / this.pageSize));
  protected readonly pageItems = computed(() => this.filtered().slice(this.page() * this.pageSize, (this.page() + 1) * this.pageSize));
  private readonly names = computed(() => new Map(this.customers().map(c => [c.id, c.name])));

  ngOnInit(): void {
    this.load();
    this.api.customers().subscribe(c => this.customers.set(c));
    this.api.products().subscribe(p => this.products.set(p));
  }

  load(): void {
    this.api.orders().subscribe({ next: o => this.orders.set(o), error: e => this.fail(e) });
  }

  customerName(id: string): string { return this.names().get(id) ?? id.slice(0, 8); }

  addLine(): void { this.lines.push({ productId: '', quantity: 1, discount: 0 }); }

  estimate(): number {
    return this.lines.reduce((sum, l) => {
      const p = this.products().find(x => x.id === l.productId);
      return sum + (p ? p.price * l.quantity * (1 - l.discount / 100) : 0);
    }, 0);
  }

  create(): void {
    const body = {
      customerId: this.customerId, deliveryDate: this.deliveryDate, deliveryAddress: this.deliveryAddress,
      lines: this.lines.filter(l => l.productId)
    };
    this.api.createOrder(body).subscribe({
      next: id => {
        this.ok(`Commande ${id.slice(0, 8)} créée, réservation du stock en cours...`);
        this.lines = [{ productId: '', quantity: 1, discount: 0 }];
        setTimeout(() => { this.load(); this.api.products().subscribe(p => this.products.set(p)); }, 1500);
      },
      error: e => this.fail(e)
    });
  }

  changeStatus(o: Order, status: OrderStatus): void {
    const reason = status === 'ABANDONED' ? (prompt('Motif de l\'abandon', 'Annulée par l\'administrateur') ?? '') : '';
    this.api.changeOrderStatus(o.id, status, reason).subscribe({
      next: () => { this.ok(`Commande ${o.id.slice(0, 8)} : ${this.labels[status]}`); setTimeout(() => this.load(), 800); },
      error: e => this.fail(e)
    });
  }

  private ok(text: string): void { this.isError.set(false); this.message.set(text); }
  private fail(e: any): void { this.isError.set(true); this.message.set(errorMessage(e)); }
}
