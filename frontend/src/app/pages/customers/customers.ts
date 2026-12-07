import { Component, inject, OnInit, signal } from '@angular/core';
import { DatePipe, JsonPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { ApiService, Customer, errorMessage, StoredEvent } from '../../services/api.service';
import { SecurityService } from '../../services/security.service';

@Component({
  selector: 'app-customers',
  imports: [FormsModule, DatePipe, JsonPipe],
  template: `
    <div class="d-flex justify-content-between align-items-center mb-3">
      <h3 class="mb-0"><i class="bi bi-people"></i> Clients <small class="text-muted fs-6">customer-service</small></h3>
      <input class="form-control w-auto" placeholder="Rechercher un nom..." [(ngModel)]="keyword" (keyup.enter)="load()" />
    </div>
    @if (message()) { <div class="alert" [class.alert-danger]="isError()" [class.alert-success]="!isError()">{{ message() }}</div> }
    <div class="row">
      <div [class]="security.isAdmin() ? 'col-lg-8' : 'col-12'">
        <table class="table table-hover align-middle bg-white">
          <thead><tr><th>Nom</th><th>Adresse</th><th>Email</th><th>Téléphone</th>@if (security.isAdmin()) {<th></th>}</tr></thead>
          <tbody>
            @for (c of customers(); track c.id) {
              <tr>
                <td>{{ c.name }}</td><td>{{ c.address }}</td><td>{{ c.email }}</td><td>{{ c.phone }}</td>
                @if (security.isAdmin()) {
                  <td class="text-end text-nowrap">
                    <button class="btn btn-sm btn-outline-primary me-1" (click)="edit(c)" title="Modifier"><i class="bi bi-pencil"></i></button>
                    <button class="btn btn-sm btn-outline-secondary" (click)="showEvents(c)" title="Événements"><i class="bi bi-clock-history"></i></button>
                  </td>
                }
              </tr>
            } @empty { <tr><td colspan="5" class="text-muted">Aucun client</td></tr> }
          </tbody>
        </table>
        @if (events().length) {
          <div class="card">
            <div class="card-header">Event Store : historique du client <b>{{ eventsOf() }}</b></div>
            <ul class="list-group list-group-flush small">
              @for (e of events(); track e.sequence) {
                <li class="list-group-item"><b>#{{ e.sequence }} {{ e.type }}</b> <span class="text-muted">{{ e.timestamp | date: 'dd/MM HH:mm:ss' }}</span>
                  <pre class="mb-0">{{ e.payload | json }}</pre></li>
              }
            </ul>
          </div>
        }
      </div>
      @if (security.isAdmin()) {
        <div class="col-lg-4">
          <form class="card card-body" (ngSubmit)="save()">
            <h5>{{ editingId ? 'Modifier le client' : 'Nouveau client' }}</h5>
            <input class="form-control mb-2" name="name" placeholder="Nom" [(ngModel)]="form.name" required />
            <input class="form-control mb-2" name="address" placeholder="Adresse" [(ngModel)]="form.address" />
            <input class="form-control mb-2" name="email" placeholder="Email" [(ngModel)]="form.email" />
            <input class="form-control mb-3" name="phone" placeholder="Téléphone" [(ngModel)]="form.phone" />
            <div class="d-flex gap-2">
              <button class="btn btn-primary">Enregistrer</button>
              @if (editingId) { <button type="button" class="btn btn-outline-secondary" (click)="reset()">Annuler</button> }
            </div>
          </form>
        </div>
      }
    </div>
  `
})
export class Customers implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly security = inject(SecurityService);
  protected readonly customers = signal<Customer[]>([]);
  protected readonly events = signal<StoredEvent[]>([]);
  protected readonly eventsOf = signal('');
  protected readonly message = signal('');
  protected readonly isError = signal(false);
  protected keyword = '';
  protected editingId: string | null = null;
  protected form: Partial<Customer> = {};

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.customers(this.keyword).subscribe({ next: c => this.customers.set(c), error: e => this.fail(e) });
  }

  edit(c: Customer): void { this.editingId = c.id; this.form = { ...c }; }

  reset(): void { this.editingId = null; this.form = {}; }

  save(): void {
    const request: Observable<unknown> = this.editingId ? this.api.updateCustomer(this.editingId, this.form) : this.api.createCustomer(this.form);
    request.subscribe({
      next: () => {
        this.notify(this.editingId ? 'Client modifié' : 'Client créé');
        this.reset();
        setTimeout(() => this.load(), 600); // la projection (partie Query) est mise a jour de facon asynchrone
      },
      error: e => this.fail(e)
    });
  }

  showEvents(c: Customer): void {
    this.eventsOf.set(c.name);
    this.api.events('customers', c.id).subscribe({ next: ev => this.events.set(ev), error: e => this.fail(e) });
  }

  private notify(text: string): void { this.isError.set(false); this.message.set(text); }
  private fail(e: any): void { this.isError.set(true); this.message.set(errorMessage(e)); }
}
