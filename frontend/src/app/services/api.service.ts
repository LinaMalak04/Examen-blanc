import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export interface Customer { id: string; name: string; address: string; email: string; phone: string; }
export interface Category { id: string; name: string; description: string; }
export type ProductState = 'DISPONIBLE' | 'RUPTURE' | 'PRODUCTION' | 'ABANDON';
export interface Product { id: string; name: string; price: number; quantity: number; state: ProductState; category?: Category; }
export type OrderStatus = 'CREATED' | 'ACTIVATED' | 'ABANDONED' | 'PREPARATION' | 'SHIPPED' | 'DELIVERED';
export interface OrderLine { id: string; productId: string; quantity: number; unitPrice: number; discount: number; amount: number; }
export interface Order {
  id: string; customerId: string; orderDate: string; deliveryDate: string; deliveryAddress: string;
  status: OrderStatus; statusReason?: string; total: number; lines: OrderLine[];
}
export interface StoredEvent { sequence: number; type: string; timestamp: string; payload: any; }
export interface WindowStats { start: number; end: number; count: number; total: number; }
export interface AnalyticsSnapshot { status: string; lastWindow: WindowStats | null; windows: WindowStats[]; }

export const STATUS_LABELS: Record<OrderStatus, string> = {
  CREATED: 'Créée', ACTIVATED: 'Activée', ABANDONED: 'Abandonnée',
  PREPARATION: 'En préparation', SHIPPED: 'Expédiée', DELIVERED: 'Livrée'
};
export const STATUS_COLORS: Record<OrderStatus, string> = {
  CREATED: 'secondary', ACTIVATED: 'primary', ABANDONED: 'danger', PREPARATION: 'warning', SHIPPED: 'info', DELIVERED: 'success'
};
export const NEXT_STATUSES: Record<OrderStatus, OrderStatus[]> = {
  CREATED: ['ACTIVATED', 'ABANDONED'], ACTIVATED: ['PREPARATION', 'ABANDONED'], PREPARATION: ['SHIPPED', 'ABANDONED'],
  SHIPPED: ['DELIVERED'], DELIVERED: [], ABANDONED: []
};

/** Message lisible a partir d'une erreur HTTP renvoyee par la gateway. */
export function errorMessage(e: HttpErrorResponse): string {
  if (e.status === 401) return 'Non authentifié (401)';
  if (e.status === 403) return 'Accès refusé : action réservée au rôle ADMIN (403)';
  let body = e.error;
  if (typeof body === 'string') {
    try { body = JSON.parse(body); } catch { /* texte brut */ }
  }
  const message: string | undefined = body?.error;
  return message ? message.replace(/^An exception was thrown by the remote message handling component: /, '') : `Erreur HTTP ${e.status}`;
}

/** Tous les appels passent par la gateway (Spring Cloud Gateway), qui route vers les micro-services. */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.gatewayUrl + '/api';

  customers(keyword = ''): Observable<Customer[]> { return this.http.get<Customer[]>(`${this.api}/customers`, { params: { keyword } }); }
  createCustomer(c: Partial<Customer>): Observable<string> { return this.http.post(`${this.api}/customers`, c, { responseType: 'text' }); }
  updateCustomer(id: string, c: Partial<Customer>): Observable<void> { return this.http.put<void>(`${this.api}/customers/${id}`, c); }

  categories(): Observable<Category[]> { return this.http.get<Category[]>(`${this.api}/categories`); }
  createCategory(c: Partial<Category>): Observable<string> { return this.http.post(`${this.api}/categories`, c, { responseType: 'text' }); }
  products(keyword = ''): Observable<Product[]> { return this.http.get<Product[]>(`${this.api}/products`, { params: { keyword } }); }
  createProduct(p: any): Observable<string> { return this.http.post(`${this.api}/products`, p, { responseType: 'text' }); }
  changeProductState(id: string, state: ProductState): Observable<void> { return this.http.put<void>(`${this.api}/products/${id}/state`, { state }); }
  addStock(id: string, quantity: number): Observable<void> { return this.http.post<void>(`${this.api}/products/${id}/stock`, { quantity }); }

  orders(): Observable<Order[]> { return this.http.get<Order[]>(`${this.api}/orders`); }
  order(id: string): Observable<Order> { return this.http.get<Order>(`${this.api}/orders/${id}`); }
  createOrder(o: any): Observable<string> { return this.http.post(`${this.api}/orders`, o, { responseType: 'text' }); }
  changeOrderStatus(id: string, status: OrderStatus, reason = ''): Observable<void> {
    return this.http.put<void>(`${this.api}/orders/${id}/status`, { status, reason });
  }
  events(kind: 'orders' | 'products' | 'customers', id: string): Observable<StoredEvent[]> {
    return this.http.get<StoredEvent[]>(`${this.api}/${kind}/${id}/events`);
  }

  analyticsStreamUrl(): string { return `${this.api}/analytics/stream?seconds=60`; }
}
