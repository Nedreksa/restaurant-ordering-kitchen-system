# Design Pattern Explanations and Trade-offs

This document explains why the project uses each pattern, how the current code applies it, and what the design gains and gives up. The patterns are tied to concrete restaurant workflows; they are not interchangeable labels or claims that one design is always best. For a compact mapping from pattern roles to implementation classes and for the UML diagrams, see the [project guide](../PROJECT_GUIDE.md).

## Builder — constructing a valid order

### Problem and implementation

An order has several related values: table number, one or more menu lines, quantities, item notes, order notes, priority, identifiers, creation time, preparation estimates, and total price. Constructing it with a long positional constructor would make call sites hard to read and would spread validation and calculations across the CLI.

`OrderBuilder` is the Builder. Its fluent methods (`tableNumber`, `addItem`, `orderNotes`, and `priority`) collect the choices for one order. `build()` checks that the table is positive, at least one line exists, and every quantity is positive. It then creates line and order identifiers, records the creation time, calculates the quantity-adjusted preparation time and total, and returns the immutable `Order` product. `OrderDirector` is an optional Director used to create repeatable multi-station demo orders; ordinary orders can use the builder directly.

### Why it fits and what it costs

The builder keeps order assembly readable while centralizing rules that must hold for every order. Compared with a telescoping constructor, callers do not have to remember the position of optional values or duplicate total and preparation calculations. Compared with a dedicated order factory, the fluent builder also supports different combinations of lines and notes without adding a factory method for every combination.

This adds a mutable assembly object and one more type to learn. The builder does not reset itself after `build()`, so callers should create a fresh `OrderBuilder` for each order. Reusing one builder retains its pending lines and can create another order from them. A small fixed form with only a few required values might be simpler as a constructor; the builder is justified here by the optional order fields and centralized validation.

## Decorator — composing menu add-ons

### Problem and implementation

Customers can customize a menu item with add-ons such as extra cheese, sauce, an extra ingredient, or a portion upgrade. Creating a subclass for every possible combination would multiply classes as combinations grow.

The shared `MenuItem` interface is the Component. `BaseMenuItem` is a concrete base item; `MenuItemDecorator` wraps another `MenuItem` and delegates values it does not change. `PricedAddOnDecorator` supplies the shared accumulation behavior, and classes such as `ExtraCheeseDecorator`, `SauceDecorator`, `ExtraIngredientDecorator`, and `PortionUpgradeDecorator` provide concrete add-ons. Each wrapper adds its fee and label and, when configured, extra preparation minutes. Wrappers can be composed at runtime. The station type remains that of the wrapped item, so an add-on does not silently route work to another station.

### Why it fits and what it costs

Decorator lets the order contain combinations without a separate product subclass for each combination. It also keeps the base menu item reusable and makes each add-on's price and preparation effect explicit. A single `AddOn` list interpreted by `BaseMenuItem` could be simpler for a small, data-driven catalogue, but would require the item to understand and calculate every add-on rule. Decorators isolate those changes and work through the existing `MenuItem` interface.

The cost is a wrapper chain: reading a value delegates through each decorator, and debugging a deeply customized item requires following that chain. The current wrappers accumulate price, description, add-on labels, and preparation time; they do not model ingredient inventory or a general dietary/allergen policy. Those concerns should not be inferred from the presence of the pattern. Add-on compatibility and duplicate-add-on rules also need explicit domain rules if the product later requires them.

## State — enforcing the order lifecycle

### Problem and implementation

Order actions depend on the current lifecycle state. A placed order can begin preparation or be cancelled; an order in preparation can become ready only after its items are ready; a ready order can be delivered. A delivered or cancelled order is terminal. Scattering these rules across CLI handlers risks allowing the same action in one entry point and rejecting it in another.

`ManagedOrder` is the Context. It wraps the immutable `Order`, tracks item statuses and transition history, and delegates lifecycle actions to its current `OrderState`. `OrderState` defines the state behavior; `PlacedState`, `PreparingState`, `ReadyState`, `DeliveredState`, and `CancelledState` implement it. Valid transitions update the context, while invalid ones raise `InvalidOrderStateTransitionException`. Item-level changes are coordinated with the order-level state: the first started item moves the order into preparation, and the order becomes ready when all its items are ready.

### Why it fits and what it costs

The state-specific classes keep allowed actions near the state that governs them. Adding a new state can be implemented as a focused class instead of extending one growing conditional in every command handler. An enum plus a `switch` would use fewer classes and could be appropriate for a tiny, stable lifecycle; here it would concentrate more transition rules in a shared branch and make it easier for callers to implement inconsistent checks.

The State pattern adds several classes and requires careful coordination between item progress and the order lifecycle. The current model represents the project's defined workflow; it does not imply support for partial cancellation, refunds, or arbitrary user-defined transitions. Those would require new domain rules and tests, not merely another state class.

## Command — running and recording kitchen actions

### Problem and implementation

Kitchen actions such as starting preparation, marking an item ready, delivering or cancelling an order, advancing simulated time, and applying a recovery plan need validation and consistent handling. Calling the kitchen facade directly from every console branch is straightforward, but it spreads invocation behavior and makes a common action history harder to maintain.

`KitchenCommand` represents one action as an object. Concrete commands such as `StartPreparationCommand`, `MarkReadyCommand`, `DeliverOrderCommand`, `CancelOrderCommand`, `AdvanceTimeCommand`, and `ApplyRecoveryPlanCommand` call the `KitchenFacade` receiver. `CommandKitchenOperations` turns the kitchen CLI operations into commands, while `CommandInvoker` executes them and records successes and expected domain/argument failures in `CommandRecord` history. The facade remains responsible for the kitchen business rules; a command does not duplicate those rules.

### Why it fits and what it costs

The invoker gives command-based actions one execution path and a consistent in-memory history. It also keeps CLI input handling separate from the operation on the kitchen. Direct facade calls would need fewer types and would be reasonable for a small console with no shared invocation or history requirement.

The trade-off is one command class per action plus object creation and indirection through the invoker. The current history is in memory and is not a durable audit log. Undo, redo, persistence, and replay are not implemented; the project explicitly uses Command for uniform execution and attempt history, not as a promise of those capabilities. Order submission and read-only `KitchenService` queries are direct facade calls, so the document does not claim that every kitchen interaction is a command.

## Strategy — comparing recovery-planning policies

### Problem and implementation

When a station is disrupted, different service goals can prefer different queue orders. Bringing one table's dishes out together may conflict with finishing short work quickly. Embedding every policy in `RecoverySimulationEngine` would couple the comparison flow to a growing set of algorithms.

`RecoveryPlanningStrategy` defines the common planning contract. `TableSyncRecoveryStrategy` and `LoadBalancingRecoveryStrategy` are interchangeable concrete strategies, and `RecoverySimulationEngine` is the context that runs them. The engine supplies each strategy with the same immutable `KitchenSnapshot`, `DisruptionScenario`, and matching `ImpactReport`; it validates each returned plan and calculates comparable metrics with the shared `DurationEstimator`. Plans are recommendations with `approved=false`; strategies do not modify the live kitchen.

`TableSyncRecoveryStrategy` tests deterministic adjacent swaps of queued tasks and prefers, in order, a smaller largest within-table ready-time gap, a lower average open-order wait, and a shorter makespan. It stops when no tested swap improves the result or after 50 rounds. It is a bounded local search and does not guarantee a global optimum.

`LoadBalancingRecoveryStrategy` orders queued tasks independently at each station by shortest remaining preparation time, then by their existing queue position and task ID for deterministic ties. It can finish short jobs earlier, but a long job may wait longer and dishes for one table may become less synchronized. It does not transfer tasks between stations or reorder active work.

### Why it fits and what it costs

Both policies can be evaluated against the same starting state without adding policy-specific branches to the engine. A single fixed FIFO policy would be smaller, but it could not show how alternative service goals change predicted outcomes. A conditional in the engine could select policies initially, but each new policy would expand and couple that orchestration logic.

The Strategy interface and shared validation add code and require every strategy to respect the same snapshot, scenario, plan, and metric contracts. Strategy results are heuristics, not guarantees: their usefulness depends on the chosen objective and on the project's estimated preparation times. The product therefore shows the measured trade-offs and asks a manager to choose and approve; it does not claim a universally best plan or automatically apply a recommendation.

## How the patterns work together

The patterns address different boundaries in one flow: Builder and Decorator assemble a customized order; State protects its kitchen lifecycle; Command represents and records explicit kitchen actions; Strategy compares recovery policies against an isolated snapshot. Their costs are justified by these separate variation points. Where a boundary is small or stable, a direct constructor, method call, enum, or fixed policy would be simpler. The project uses the patterns where the corresponding variation or rule boundary exists, rather than adding patterns to maximize their count.
