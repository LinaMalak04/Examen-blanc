import { Component, inject, OnInit, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService, Category, errorMessage, Product, ProductState } from '../../services/api.service';
import { SecurityService } from '../../services/security.service';

@Component({
  selector: 'app-products',
  imports: [FormsModule, DecimalPipe],
  template: `
    <div class="d-flex justify-content-between align-items-center mb-3">
      <h3 class="mb-0"><i class="bi bi-box-seam"></i> Produits <small class="text-muted fs-6">inventory-service</small></h3>
      <input class="form-control w-auto" placeholder="Rechercher un produit..." [(ngModel)]="keyword" (keyup.enter)="load()" />
    </div>
    @if (message()) { <div class="alert" [class.alert-danger]="isError()" [class.alert-success]="!isError()">{{ message() }}</div> }
    <div class="row">
      <div [class]="security.isAdmin() ? 'col-lg-8' : 'col-12'">
        <table class="table table-hover align-middle bg-white">
          <thead><tr><th>Produit</th><th>Catégorie</th><th class="text-end">Prix</th><th class="text-end">Stock</th><th>État</th>@if (security.isAdmin()) {<th>Actions</th>}</tr></thead>
          <tbody>
            @for (p of products(); track p.id) {
              <tr>
                <td>{{ p.name }}</td>
                <td>{{ p.category?.name }}</td>
                <td class="text-end">{{ p.price | number: '1.2-2' }} DH</td>
                <td class="text-end">{{ p.quantity }}</td>
                <td><span class="badge bg-{{ stateColors[p.state] }}">{{ p.state }}</span></td>
                @if (security.isAdmin()) {
                  <td class="text-nowrap">
                    <select class="form-select form-select-sm d-inline-block w-auto me-1" [ngModel]="p.state" (ngModelChange)="changeState(p, $event)">
                      @for (s of states; track s) { <option [value]="s">{{ s }}</option> }
                    </select>
                    <button class="btn btn-sm btn-outline-success" (click)="addStock(p)" title="Réapprovisionner"><i class="bi bi-plus-lg"></i> Stock</button>
                  </td>
                }
              </tr>
            } @empty { <tr><td colspan="6" class="text-muted">Aucun produit</td></tr> }
          </tbody>
        </table>
        <h5 class="mt-4">Catégories</h5>
        <ul class="list-group">
          @for (c of categories(); track c.id) {
            <li class="list-group-item"><b>{{ c.name }}</b> <span class="text-muted">: {{ c.description }}</span></li>
          }
        </ul>
      </div>
      @if (security.isAdmin()) {
        <div class="col-lg-4">
          <form class="card card-body mb-3" (ngSubmit)="saveProduct()">
            <h5>Nouveau produit</h5>
            <input class="form-control mb-2" name="name" placeholder="Nom" [(ngModel)]="product.name" />
            <div class="input-group mb-2"><input class="form-control" type="number" name="price" placeholder="Prix" [(ngModel)]="product.price" /><span class="input-group-text">DH</span></div>
            <input class="form-control mb-2" type="number" name="quantity" placeholder="Quantité en stock" [(ngModel)]="product.quantity" />
            <select class="form-select mb-2" name="state" [(ngModel)]="product.state">
              @for (s of states; track s) { <option [value]="s">{{ s }}</option> }
            </select>
            <select class="form-select mb-3" name="categoryId" [(ngModel)]="product.categoryId">
              <option value="">-- Catégorie --</option>
              @for (c of categories(); track c.id) { <option [value]="c.id">{{ c.name }}</option> }
            </select>
            <button class="btn btn-primary">Créer le produit</button>
          </form>
          <form class="card card-body" (ngSubmit)="saveCategory()">
            <h5>Nouvelle catégorie</h5>
            <input class="form-control mb-2" name="cname" placeholder="Nom" [(ngModel)]="category.name" />
            <input class="form-control mb-3" name="cdesc" placeholder="Description" [(ngModel)]="category.description" />
            <button class="btn btn-outline-primary">Créer la catégorie</button>
          </form>
        </div>
      }
    </div>
  `
})
export class Products implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly security = inject(SecurityService);
  protected readonly products = signal<Product[]>([]);
  protected readonly categories = signal<Category[]>([]);
  protected readonly message = signal('');
  protected readonly isError = signal(false);
  protected readonly states: ProductState[] = ['DISPONIBLE', 'RUPTURE', 'PRODUCTION', 'ABANDON'];
  protected readonly stateColors: Record<ProductState, string> = { DISPONIBLE: 'success', RUPTURE: 'danger', PRODUCTION: 'warning', ABANDON: 'secondary' };
  protected keyword = '';
  protected product: any = { state: 'DISPONIBLE', categoryId: '' };
  protected category: Partial<Category> = {};

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.products(this.keyword).subscribe({ next: p => this.products.set(p), error: e => this.fail(e) });
    this.api.categories().subscribe({ next: c => this.categories.set(c), error: e => this.fail(e) });
  }

  saveProduct(): void {
    this.api.createProduct(this.product).subscribe({
      next: () => { this.ok('Produit créé'); this.product = { state: 'DISPONIBLE', categoryId: '' }; this.reload(); },
      error: e => this.fail(e)
    });
  }

  saveCategory(): void {
    this.api.createCategory(this.category).subscribe({
      next: () => { this.ok('Catégorie créée'); this.category = {}; this.reload(); },
      error: e => this.fail(e)
    });
  }

  changeState(p: Product, state: ProductState): void {
    this.api.changeProductState(p.id, state).subscribe({
      next: () => { this.ok(`${p.name} : état ${state}`); this.reload(); },
      error: e => { this.fail(e); this.reload(); }
    });
  }

  addStock(p: Product): void {
    const value = prompt(`Quantité à ajouter au stock de ${p.name}`, '10');
    if (!value) return;
    this.api.addStock(p.id, Number(value)).subscribe({
      next: () => { this.ok(`Stock de ${p.name} augmenté de ${value}`); this.reload(); },
      error: e => this.fail(e)
    });
  }

  private reload(): void { setTimeout(() => this.load(), 600); }
  private ok(text: string): void { this.isError.set(false); this.message.set(text); }
  private fail(e: any): void { this.isError.set(true); this.message.set(errorMessage(e)); }
}
