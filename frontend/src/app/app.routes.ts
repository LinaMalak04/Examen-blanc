import { Routes } from '@angular/router';
import { authGuard } from './services/auth.guard';
import { Home } from './pages/home/home';
import { Customers } from './pages/customers/customers';
import { Products } from './pages/products/products';
import { Orders } from './pages/orders/orders';
import { OrderDetails } from './pages/order-details/order-details';
import { Analytics } from './pages/analytics/analytics';
import { Forbidden } from './pages/forbidden/forbidden';

export const routes: Routes = [
  { path: '', component: Home },
  { path: 'customers', component: Customers, canActivate: [authGuard], data: { role: 'USER' } },
  { path: 'products', component: Products, canActivate: [authGuard], data: { role: 'USER' } },
  { path: 'orders', component: Orders, canActivate: [authGuard], data: { role: 'USER' } },
  { path: 'orders/:id', component: OrderDetails, canActivate: [authGuard], data: { role: 'USER' } },
  { path: 'analytics', component: Analytics, canActivate: [authGuard], data: { role: 'USER' } },
  { path: 'forbidden', component: Forbidden },
  { path: '**', redirectTo: '' }
];
