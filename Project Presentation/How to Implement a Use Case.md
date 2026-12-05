---
title: "How to Implement a Use Case: CSC207H1F 20269 (All Sections): Software Design"
source: "https://q.utoronto.ca/courses/444184/pages/how-to-implement-a-use-case"
author:
published:
created: 2026-12-04
description:
tags:
  - "clippings"
---
Writing a use case in Clean Architecture can seem like a lot of work at first because there are many pieces. The good news is that the pieces fit together in a predictable way. Once you have implemented a few use cases, the process becomes much more straightforward.

We recommend treating the following as a checklist whenever your team starts implementing a new use case.

> **A note about the order of these steps:** the order below is a common workflow that many teams find helpful, but it is not the only way to build a use case.
> 
> For example, many teams find it useful to start by sketching what the user interface should look like before and after the use case is performed. Thinking about the View early can help clarify what information the user needs to provide and what information should be displayed as a result.
> 
> Similarly, you may discover that you need additional entities, DAO methods, or tests after you have already started implementing another part of the use case. Software development is naturally iterative, so expect to move back and forth between these steps as your design evolves.
> 
> The important thing is not the exact order in which you complete the steps, but rather that all of the pieces are eventually implemented and connected together correctly.

#### Prerequisite: Have a completed Use Case template

First, make sure you have written up your use case as we learned in class. Taking the time to document what you are trying to implement will make the following steps easier.

#### Step 0: UI Sketch

Optionally, you may find it useful to draw a sketch of what the view will look like before and after the use case executes. While the view is of course a detail, this can help make things more concrete as you begin development. At any point, you can then turn the "before view" sketch into code.

#### Step 1: Identify the Entities You Need

Start by thinking about the information your use case needs to work with.

For example, suppose your application needs a `BankAccount` entity with an account number and balance. If that entity does not already exist, create it first.

As you work through your use cases, you will often discover additional entities that need to be added to your design.

#### Step 2: Define the Input Data and Output Data

Next, think about the action the user wants to perform.

What information must be provided to carry out the action? This information belongs in the Input Data class.

For example, if a user wants to check the balance of a bank account, they must provide an account number. The account number would therefore be stored in the Input Data object.

Now think about the result of the action.

What information needs to be returned? How should the user interface change?

If the user is checking an account balance, the balance itself might be returned in the Output Data object. Once you know what information is needed, you can create the Output Data class.

#### Step 3: Determine What Data Access Is Required

The Interactor typically needs to read, create, update, or delete data. Think about the operations it needs to perform before worrying about implementation details.

Using the bank account example, the Interactor may need a method such as:

```
BankAccount getBankAccount(String accountNumber)
```

This operation belongs in your Data Access Interface (DAI).

The Interactor should depend only on the interface, not on a specific DAO implementation.

#### Step 4: Create a Simple DAO Implementation

At this stage, you do not need persistence.

Create the simplest DAO possible that satisfies the interface. For example, you might store entities in a `Map` rather than reading from a file or database.

You may even choose to populate the DAO with a small amount of hard-coded test data so that the Interactor can be tested immediately.

Later, your team can replace this with a more sophisticated implementation that supports persistence.

#### Step 5: Write an Interactor Unit Test

Once the Input Data, Output Data, and Data Access Interface have been planned, write a unit test for the Interactor.

The goal of this test is to clearly specify the Interactor's expected behaviour before you connect it to the UI.

Follow the examples from the signup, login, and logout use cases from lab.

Don't forget to test both successful and failure scenarios.

#### Step 6: Implement the Interactor

Now create the Input Boundary interface and the Interactor class.

We recommend using `execute` as the name of the Input Boundary method whenever possible.

In many cases, the Interactor itself will be surprisingly small because most of the preparation has already been done by the Controller, Input Data, DAO, and Entities.

Once your implementation passes all Interactor tests, you have completed the core business logic for the use case.

#### Step 7: Connect the Use Case to the UI

Now that the Interactor works, it's time to connect it to the rest of the application.

Identify the View that should trigger the use case. Add the necessary button, menu item, or other UI element.

The View gathers information from the user and passes it to the Controller.

The Controller creates the Input Data object and calls the Interactor through the Input Boundary.

At this point, the use case can be executed from the user interface.

#### Step 8: Implement the Presenter

The Presenter receives Output Data from the Interactor and updates the View Model.

It is also responsible for notifying the appropriate View when updates occur.

This might involve displaying new information, showing an error message, or switching to a different screen.

#### Step 9: Update the View

Finally, update the View so that it responds correctly when the View Model changes.

This is often the most challenging part of a Clean Architecture implementation, especially the first few times you do it.

If you get stuck, work with your teammates and refer back to the signup, login, and logout examples from lab.

---

#### Use Case Implementation Checklist

☐ Complete the Use Case template so that you know what you are implementing.

☐ Sketch the UI before and after the use case is performed.

☐ Create any new Entities needed for the use case.

☐ Define the Input Data class.

☐ Define the Output Data class.

☐ Identify the required data-access operations.

☐ Add methods to the Data Access Interface (DAI).

☐ Create a simple DAO implementation for testing.

☐ Write unit tests for the Interactor.

☐ Implement the Input Boundary and Interactor.

☐ Add tests for failure cases and boundary conditions.

☐ Create or update the Controller.

☐ Connect the View to the Controller.

☐ Implement the Presenter.

☐ Update the View Model.

☐ Update the View to respond to View Model changes.

☐ Verify that the complete use case works end-to-end.

**If you're not sure what to do next, find the first unchecked item in this list and focus on that step.**