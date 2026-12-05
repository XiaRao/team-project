## Providing background context
This is a Java project that follows the SOLID principles and Clean Architecture.   

The details of the project, especially the exact high-level program requirements, are in the `README.md` file. 

Additional specifications are in the PlantUML class diagram `Entities.puml` and the PlantUML sequence diagrams in the `UpdatedUseCaseDiagrams` folder. 

The above files serve as the foundational documents of the project. The project development strictly follows them. 

If there are major disagreements, the files above should serve as the truth. However, `README.md` is mainly a high-level document. The low-to-mid-level details are specified in the PlantUML class diagram and sequence diagrams listed above. There could be very minor discrepancies between the implementation and the sequence diagrams here, but the discrepancies are only minor and mainly at the implementation level and not in the flow of the process described in the sequence diagrams. 

The project would not be limited to the MVP scope. All of the nice-to-have features listed in the `README.md` file have been fully implemented. 

Note that there are noticeable discrepancies between how the use cases are divided in the `README.md` file and how they are divided in the sequence diagrams in the `UpdatedUseCaseDiagrams` folder. If there are conflicts, always refer to the sequence diagrams in the `UpdatedUseCaseDiagrams` folder. The `README.md` file contains the high-level division of the use cases, but as things get more technical, some of the stories don't group together, so the sequence diagrams in the `UpdatedUseCaseDiagrams` folder contain the grouping that makes sense in terms of implementation. *When referring to use cases, always use these sequence diagrams instead of the `README.md` file.*

The goal of the project is to complete it with the simplest design that is yet flexible enough to follow the SOLID principles and Clean Architecture. 

---

## Project design
### Clean Architecture core rules
Clean Architecture requires that source code dependencies only point inward toward high-level business logic. Inner layers must remain independent of external frameworks and low-level implementation details, such as databases and user interfaces. You must apply the Dependency Inversion Principle by using interfaces defined by inner layers and implemented by outer layers, allowing the flow of control to move outward without violating the dependency rule. Concerns must be separated to ensure high cohesion and low coupling throughout the software design.
### Understanding the Clean Architecture components
- The `Controller` converts raw user input into a transient `InputData` object for a single use case execution. 
- This object is passed as an argument to the Input Boundary's `execute()` method rather than being stored as a field within the `Interactor`, keeping the `Interactor` stateless with respect to execution-specific input data. 
- Defining the `InputBoundary` interface before implementing the `Interactor` allows the `Controller` to be developed independently of the `Interactor`'s implementation.
- The `Interactor` communicates its results through the `OutputBoundary` interface rather than depending directly on the concrete `Presenter`. 
- After completing the business logic, the Interactor packages the results into an `OutputData` object and passes it to the `Presenter` through the Output Boundary interface. 
    - The `Presenter` maps the `OutputData` into a new `State` object. 
- The `Presenter` receives the `ViewModel` through its constructor and stores it as a field, allowing it to update the `ViewModel`'s state after the use case finishes. 
- These connections are typically established during application initialization. 
- The `ViewModel` does not hold a direct reference to the concrete `View`. 
    - Instead, the `View` registers itself as a listener to observe changes in the `ViewModel`'s state, following the Observer Pattern. 
    - The `ViewModel` contains a `State` object as a private field to store UI data for the View to display. 
- The `View` takes the `ViewModel` as a constructor argument to register itself as an observer. 
    - This setup implements the Observer Pattern, allowing the `View` to listen for state changes in the `ViewModel`. 
    - The `ViewModel` maintains a list of listener references through an interface rather than referencing concrete `View` classes. 
    - The `View` uses its `ViewModel` reference to register itself as a listener during initialization. 
    - Upon receiving a notification, the `View` uses its reference to retrieve the updated data from the `ViewModel`, ensuring that the UI remains synchronized with the `ViewModel`'s state. 
- The `Main` component is responsible for assembling and wiring the application during initial startup and is not involved in runtime data flow. 
    - Constructor injection makes dependencies explicit, avoids reliance on global variables, and simplifies isolated unit testing. 
    - The `Main` component creates instances of the `Controller`, `Interactor`, and `Presenter`. 
    - These components are connected by passing them into each other's constructors. 
    - This process is a form of dependency injection that maintains clean boundaries. It allows the system to remain flexible and easily testable.
- The `AppBuilder` is a helper component that simplifies the complex assembly of the Clean Architecture system by implementing the Builder Pattern. 
    - It provides a fluent interface for constructing and wiring application components for use cases step by step. 
    - The `Main` component serves as the application's entry point and delegates the complex tasks of component instantiation and dependency injection to `AppBuilder`. 
    - This separation ensures that application components are properly connected while keeping the `Main` component clean and its responsibilities simplified.
- The `Main` component acts as a driver that assembles the Clean Architecture system by creating and connecting objects. 
    - This assembly process uses ***Dependency Injection*** to pass dependencies into constructors. 
    - Objects are instantiated in an inside-out order of composition because each dependency must exist before it can be injected into another object. 
    - The `Presenter` is created first, followed by the `Interactor`, and finally the `Controller`. 
    - Each use case is assembled as a chain of composition in which objects hold references to their dependencies, enabling data flow between layers. 
    - The `AppBuilder` simplifies this process by organizing the creation and connection of these components. 
- The `View` updates the `ViewModel`'s state immediately as the user types into the text fields using `DocumentListener`. 
    - This ensures that the `ViewModel` holds the current user input before the use case begins. 
    - The `DocumentListener` is a Java Swing interface used to detect text changes in UI components. 
    - In general software design, this mechanism is referred to as ***State Synchronization*** or ***Data Binding***. 
### Implementing use case interactor unit testing
- Isolate the use case Interactor from external systems by depending on interfaces rather than concrete implementations. 
    - By depending on interfaces rather than concrete implementations, the use case interactor remains independent of external systems, allowing low-level details such as databases and UI frameworks to be changed or replaced without modifying the core business logic. 
- Use test doubles, such as mocks, fakes, or recorders, to simulate dependencies and capture output data. 
    - Test doubles are simplified objects that replace real production components during testing to isolate the code being tested and enable controlled verification of its behavior. 
- Verify that the Interactor correctly updates the state of the data access object and communicates the expected success or failure data to the presenter through the output boundary interface. 
- Test both successful execution paths and failure scenarios to ensure comprehensive coverage of the use case's business logic. 
- Keep tests isolated and focused on individual execution paths.
    - Individual execution paths are specific logical branches within a use case interactor that are triggered by given inputs, such as a success scenario or a specific error condition. 
- Entities are typically used as ***REAL*** objects rather than test doubles.
- An `OutputRecorder` acts as the `Presenter` that implements the `OutputBoundary` interface, capturing data that the Interactor would normally send to a presenter and storing it in fields for later verification. 
### `API` services
- Place API interfaces in the Use Case layer to follow the Dependency Inversion Principle. 
- Implement the actual API logic in the Frameworks and Drivers layer to keep external implementation details separate from business logic. 
- Use separate boundaries for not-so-similar APIs to follow the Interface Segregation Principle.
### Handling current user
A shared ***session management*** component can maintain synchronized ***session data*** across application components through dependency injection. Controllers can remain persistent across user sessions without requiring recreation. The ***Session Manager*** is shared across Controllers and Presenters within the Interface Adapters layer.

Constructor injection involves providing objects with their required dependencies at the time of their creation. The `Main` component creates a single session instance that provides access to the user ID of the current active user and passes it into the constructors of controllers that require it. This approach makes dependencies explicit and avoids global state by limiting access to the session to objects that explicitly receive it. It also simplifies isolated unit testing by allowing test session data to be injected in place of actual session data.

The ***Use Case Interactor*** is responsible for updating the shared session state after a successful login.

The `Main` component creates a single instance of the `SessionManager` to be shared across the application. Through dependency injection, this shared instance is provided to every use case that requires access to session data. Because the relevant components hold references to the same object, when the login use case updates the session data, the changes are immediately visible to the other components holding the same reference. This design allows the monitoring use case to access the user data obtained during the login process while maintaining consistent user state across the application without creating separate session managers.

Sharing state through composition involves explicitly injecting the same shared instance into the components that need it. Components should depend on interfaces rather than concrete implementations to follow the Dependency Inversion Principle and keep high-level logic decoupled from implementation details. 

The session management interface belongs in the Use Case layer, while its concrete implementation belongs in the Interface Adapters layer. Interactors depend on this abstraction to access session data without knowing how it is managed or stored. This separation follows the ***Dependency Inversion Principle*** by ensuring that high-level business logic depends on abstractions rather than concrete implementations. 

`InputData` is a short-lived data structure used to transfer information for a single use case execution, whereas `SessionManager` is a stateful service that maintains shared session state across multiple use case executions. This is why long-term session state cannot be treated as a simple one-time data transfer object. This interface lives in the Use Case layer to keep business logic decoupled from specific storage mechanisms. 

## Notation for PlantUML class diagrams
```markdown
Limit the class diagram relationship notation to the following:
- `..|>` represents Interface Realization/Implementation (dashed line with an open arrow).  
- `--|>` represents Inheritance/Generalization (solid line with an open arrow).  
- `o-->` represents Aggregation (a hollow diamond pointing to the owner/container).  
    - The "\*" indicates multiplicity (e.g., Drawing holds multiple Shape objects).  
```

---
## Presentation
- The main focus of the presentation is on the software design of the project.
- Explain why the user and task entities need to be broken down and why this significantly complicated the development process. 
- Explain why the current session management is needed for the project. 