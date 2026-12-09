# 0008. The open circle is a nested navigation graph

- Status: Accepted
- Date: 2026-12-09

## Context

Every screen inside a circle (Home, Activity, Entry, Members, Member, Circle settings, My details) carried the circle's `fundId` in its own route, and every navigation effect passed it along so the next route could be built (audit Phase 5). Navigation Compose 2.8 nests destinations with `navigation<ScreenRoute.Circle>`, but it gives a destination only its own route's arguments: only the graph's start destination also receives the graph's. The options were:

- each ViewModel takes the circle through Hilt assisted injection (`hiltViewModel(creationCallback = …)`), which adds a second way to read arguments, a factory per ViewModel and the `fundId` back in every route composable;
- a ViewModel scoped to the graph, or a shared `CircleScope` singleton, which the screens' ViewModels would have to be told about after creation (an `Init` action, which the architecture test forbids) or which would not survive process death;
- give every screen in the graph the graph's arguments as its ViewModels' default arguments, so they read the circle with `toRoute` like any other argument.

## Decision

The open circle is the nested graph `navigation<ScreenRoute.Circle>(startDestination = ScreenRoute.Home)`. `ScreenRoute.Circle(fundId)` is the only route with a `fundId`; the screens inside carry only their own IDs (Entry's `txId` and `isExpense`, Member's `memberDocId`). Each screen in the graph is added with `circleScreen<ScreenRoute.X>(navController)` (`presentation/navigation/CircleScope.kt`). It provides the screen with a `ViewModelStoreOwner` that is the screen's own back-stack entry with one change: its ViewModels' default arguments are the Circle entry's arguments with the screen's own on top. A ViewModel reads the circle with `savedStateHandle.toRoute<ScreenRoute.Circle>().fundId`. Opening a circle navigates to `ScreenRoute.Circle(fundId)`; popping Home pops the graph with it.

## Consequences

- One way to read arguments remains: `toRoute` on the ViewModel's `SavedStateHandle`. ViewModels see neither `Context` nor the `NavController`. The circle survives rotation and process death like any other argument, because it is saved with the ViewModel's handle.
- Only `presentation/navigation/` may look up back-stack entries or swap a screen's `ViewModelStoreOwner` (`ArchitectureTest.routeArgumentsAreReadWithToRouteInTheViewModel`). `CircleBackStackTest` checks the back stack, that only `Circle` carries a `fundId`, and that each circle screen's handle holds the circle.
- A screen other than Home added inside the graph with plain `composable<…>` would not get the circle. Use `circleScreen` for every screen in the graph, Home included, so they all work the same way.
- Sheets are not routes and still take the circle in an `Open(fundId)` action.
- `CircleBackStackTest.navigationAlone_doesNotGiveAnInnerScreenTheCircle` fails if a later Navigation version starts passing the graph's arguments down; `circleScreen` could then go.
