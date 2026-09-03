This folder acts as the centralized Spring Cloud Config repository.

Add one file per microservice:

- service-catalog-service.yml
- user-service.yml
- payment-service.yml
- notification-service.yml

Each microservice automatically loads:
1. application.yml (shared config)
2. <service-name>.yml (service-specific config)