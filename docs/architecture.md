# Актуальная архитектура

Диаграммы соответствуют Java-пакетам и SQLite-схеме итоговой версии. Mermaid отображается непосредственно в GitHub. Таблицы тарифов, автомобилей и координат отдельно не создаются: тариф заказа хранится строкой, параметры тарифа — в Java `Tariff`, автомобиль и координаты — в полях водителя.

## Use Case

```mermaid
flowchart LR
 P[Пассажир] --> O[Создать заказ]
 P --> C[Отменить ожидающий или назначенный заказ]
 P --> R[Оценить завершённую поездку]
 D[Водитель] --> A[Принять предложение]
 D --> S[Начать поездку]
 D --> E[Завершить поездку]
 D --> N[Online / offline]
 U[Оператор консоли] --> M[Добавить пассажира или водителя]
 U --> V[Просмотреть списки]
 U --> F[Экспортировать дневной CSV]
 O --> Q[BlockingQueue]
 Q --> W[Несколько диспетчеров]
 W --> B[Ближайший свободный водитель нужного тарифа]
 B --> T[Транзакционное резервирование]
 X[Виртуальные часы симуляции] --> W
```

## Class

```mermaid
classDiagram
 User <|-- Driver
 User <|-- Passenger
 User : +long id()
 User : +String name()
 Driver --> Location
 Driver --> Vehicle
 Driver --> DriverStatus
 RideOrder --> Location
 RideOrder --> OrderStatus
 Trip --> TripStatus
 PricingStrategy <|.. StandardPricing
 PricingStrategy <|.. SurgePricing
 PricingStrategy : +calculate(Tariff, BigDecimal, BigDecimal) BigDecimal
 Repository~T~ <|.. JdbcRepository~T~
 JdbcRepository~T~ <|-- DriverRepository
 JdbcRepository~T~ <|-- OrderRepository
 JdbcRepository~T~ --> Database
 TripRepository --> Database
 DispatchService --> DriverRepository
 DispatchService --> OrderRepository
 DispatchService --> TripRepository
 DispatchService --> PricingStrategy
 DispatchService --> Database
 OrderDispatcher --> DispatcherWorker
 OrderDispatcher --> OrderQueue
 DispatcherWorker --> DispatchService
 DispatcherWorker --> OrderQueue
 ReportService --> DispatchService
 SimulationEngine --> SimulationClock
 SimulationEngine --> OrderDispatcher
 SimulationEngine --> DispatchService
 SimulationEngine --> ReportService
```

`User` и `JdbcRepository<T>` — абстрактные классы; `Repository<T>` и `PricingStrategy` — интерфейсы. Модели — неизменяемые снимки БД; изменения статусов идут через `DispatchService`. Денежные значения — `BigDecimal`.

## Sequence: конкурентное назначение

```mermaid
sequenceDiagram
 participant C as Console/Simulation
 participant S as DispatchService
 participant Q as OrderQueue
 participant W as DispatcherWorker x3
 participant DB as Database/SQLite
 C->>S: submit(passenger, from, to, tariff, minutes)
 S->>DB: transaction: calculate surge, insert WAITING
 S-->>C: RideOrder
 C->>Q: enqueue(orderId)
 W->>Q: poll()
 Q-->>W: orderId
 W->>S: tryAssign(orderId)
 S->>DB: synchronized transaction
 Note over S,DB: Другой поток ждёт монитор того же Database
 S->>DB: read WAITING + nearest AVAILABLE of same tariff
 alt driver found
 S->>DB: conditional UPDATE driver BUSY
 S->>DB: UPDATE order ASSIGNED + INSERT trip CREATED
 DB-->>S: commit
 else no eligible driver
 DB-->>S: commit without assignment
 S-->>W: empty
 W->>Q: retry waiting order
 end
 C->>S: accept, start, complete, rate
 S->>DB: validate transitions, persist statuses and destination
```

Защита относится к одному экземпляру приложения с общим `Database`. База также содержит уникальные индексы активных назначений. Несколько независимых серверов и распределённая диспетчеризация не входят в границы проекта.

## ER: фактическая база

```mermaid
erDiagram
 passengers ||--o{ orders : creates
 orders ||--o{ trips : offers
 drivers ||--o{ trips : receives
 passengers {
  INTEGER id PK
  TEXT name
 }
 drivers {
  INTEGER id PK
  TEXT name
  REAL x
  REAL y
  TEXT model
  TEXT plate UK
  TEXT tariff
  TEXT status
 }
 orders {
  INTEGER id PK
  INTEGER passenger_id FK
  REAL pickup_x
  REAL pickup_y
  REAL destination_x
  REAL destination_y
  TEXT tariff
  TEXT distance_km
  TEXT minutes
  TEXT surge
  TEXT price
  TEXT status
  TEXT created_at
 }
 trips {
  INTEGER id PK
  INTEGER order_id FK
  INTEGER driver_id FK
  TEXT status
  TEXT price
  TEXT offered_at
  TEXT deadline
  TEXT accepted_at
  TEXT started_at
  TEXT completed_at
  INTEGER rating
 }
```

История предложений даёт одному заказу несколько записей trips, но индексы `one_active_order` и `one_active_driver` допускают только одну активную запись CREATED/IN_PROGRESS. Денежные десятичные значения хранятся в SQLite как TEXT без потери точности; время — UTC Instant. Схема создаётся в `Database.initialize()`.
