import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SecurityService } from '../../services/security.service';

@Component({
  selector: 'app-home',
  imports: [RouterLink],
  template: `
    <h2>Gestion des commandes : micro-services, CQRS et Event Sourcing</h2>
    <p class="text-muted">Spring Cloud (Config, Eureka, Gateway) · Axon Framework / Axon Server · MySQL · Kafka Streams · Keycloak</p>
    @if (security.username()) {
      <div class="row g-3 mt-2">
        @for (c of cards; track c.link) {
          <div class="col-md-3">
            <a class="card text-decoration-none h-100 shadow-sm" [routerLink]="c.link">
              <div class="card-body">
                <h5 class="card-title"><i class="bi {{ c.icon }}"></i> {{ c.title }}</h5>
                <p class="card-text text-muted small">{{ c.text }}</p>
              </div>
            </a>
          </div>
        }
      </div>
    } @else {
      <div class="alert alert-secondary mt-3">
        Connectez-vous avec Keycloak : <code>user1 / 1234</code> (USER) ou <code>admin1 / 1234</code> (USER + ADMIN).
      </div>
    }
  `
})
export class Home {
  protected readonly security = inject(SecurityService);
  protected readonly cards = [
    { link: '/customers', icon: 'bi-people', title: 'Clients', text: 'customer-service : création et modification (ADMIN), consultation (USER).' },
    { link: '/products', icon: 'bi-box-seam', title: 'Produits', text: 'inventory-service : catégories, produits, stock et état.' },
    { link: '/orders', icon: 'bi-cart', title: 'Commandes', text: 'order-service : commandes, Saga de réservation du stock, cycle de vie.' },
    { link: '/analytics', icon: 'bi-graph-up', title: 'Analytics', text: 'analytics-service : nombre et total des commandes par fenêtre de 5 s (Kafka Streams).' }
  ];
}
