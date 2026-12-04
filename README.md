# Project Name
Group 03 - BA2200

## Team Information

### Team Members
- Eva Verkhovsky
- Xia Rao
- Lufei Zhang
- Anjie Zhou

---

## Project Description

### Domain

***Student Task Planner*** - An App to Plan, Organize, and Prioritize Academic Tasks and Assignments:
- This app helps students organize assignments and track academic deadlines. 
- It helps students prioritize important tasks and plan their daily study workload. 
- Students can also track their progress, manage their study time effectively, and stay on top of their coursework.

---

## Epic
### Minimum Viable Product (MVP) Epic Overview
- As a university student, I want to ***create***, ***view***, ***update***, and ***monitor*** upcoming ***academic deadlines*** and ***record*** ***task completion*** progress in one centralized desktop application so that I can stay organized, ***identify*** upcoming assignments, and manage my academic responsibilities effectively.
  - Automatically ***warn*** students when a deadline falls on a public holiday.
    - Use ***Nager.Date Public Holiday API***.
  - Each task would have the option to have an estimated number of hours for completing it.
  - ***Sort*** by difficulty and sort by hours per day for the task. (Monitoring upcoming academic deadlines)
    - ***Show*** the top three tasks that need to be worked on today, ***ranked*** with the most important task to be done first.
    - Each task would also ***display*** a calculated suggested number of hours to work on the task for the day.
- Clarifications (user story extensions):
  - Users can update the task completion progress, the total number of hours to complete the task, and the deadline.
  - Tasks overdue, i.e., not completed by the deadline, would have an Overdue flag.
    - The overdue tasks would always be displayed first.
    - These overdue tasks are not part of the top three tasks.
    - The overdue tasks would always be displayed, and then the top three tasks would be displayed below the overdue tasks.

### MVP Epic components decomposition
#### Create tasks
- Task title
- Task description
- The deadline of a task
- Estimated number of hours for completing the task - default to ten hours if unspecified
- Difficulty level - default to Average
#### Update tasks
- Update the title of a task
- Update the description of a task
- Update the deadline of a task
- Update the percentage completion progress of a task
  - Mark a task as completed
- Update the estimated number of hours for completing a task
- Update the difficulty level of a task
#### Delete tasks
#### Monitoring View
- Default method to view tasks
  - Select up to three incomplete, non-overdue tasks with the earliest due dates, then sort the selected tasks by due date, earliest first. Break ties by task title during both selection and sorting. Display all incomplete overdue tasks above them without counting overdue tasks toward the limit of three.
- Additional selection and sorting algorithms
  - Top three tasks selected and sorted by hours per day.
    - The total number of days to work on the assignment would be the days from today to the due date, not including today and not including the due date.
    - The hours per day would be the estimated total number of hours multiplied by the percentage ***REMAINING*** progress of the task, divided by the total number of days as defined above.
    - The task due the next day would have an infinitely large number of hours per day, i.e., the infinity value would be greater than all other non-infinity values.
  - Top three tasks selected and sorted by difficulty.  - ***(NICE-TO-HAVE FEATURE)***
  - Top three tasks with customized sorting, i.e., choose the algorithm to select the top three tasks, and choose the algorithm to sort them. - ***(NICE-TO-HAVE FEATURE)***
    - Selecting the top three tasks and sorting tasks would use due date, difficulty level, and hours per day.
- Get comments from AI.  - ***(NICE-TO-HAVE FEATURE)***
  - Send AI the selected tasks along with their sorting order and get a comment from AI.
  - The comment from AI will be displayed in the Monitoring View alongside the selected and sorted tasks for the day.
  - To get a comment from AI, a Markdown prompt template is used. The system simply needs to add the list of tasks to the Markdown prompt, run the query, and get the prompt result.

---

### Notes and clarifications
#### Selection and sorting
- Selecting and sorting mean different things here.
- Selection is about selecting the top three items to be displayed.
- Sorting is about the order of the items to be displayed.
- The top three tasks are selected first and then sorted.
- When selecting or sorting by due date, the task with the closest due date is selected or sorted first.
- When selecting or sorting by difficulty, the hardest task is selected or sorted first.
- When selecting or sorting by hours per day, the task with the largest number of hours is selected or sorted first.
- Whenever there is a tie, sort by due date next. If there is still a tie, sort by task title.
#### For both display methods:
- The overdue tasks would ***ALWAYS*** be displayed at the top, in addition to the selected tasks.
- If the task displayed is due on a public holiday, clearly display this information.
#### Overdue tasks definition
- All tasks are assumed to be overdue at 0:00 (midnight at the ***START*** of the day.
- In practice, this means that all tasks due today are considered overdue.
#### Monitoring View
- User stories 3 and 4 both use the same monitoring view.
- The user can choose which method to sort the tasks in the view. 
- The different methods are different modes to display the tasks, not parallel displays of the same tasks. 
#### Task input field requirements
- The task title must be a non-empty string when creating or editing a task. Empty titles must be rejected before saving.
- The estimated number of hours required to complete the task must be a positive number.
- There are exactly three levels of difficulty: "Easy", "Average", and "Difficult".
#### AI comments
- The AI comments should cover both the selected top three upcoming tasks and the overdue tasks displayed above them.
- AI comments should be generated automatically when the Monitoring View opens and when its selection/order changes.
- The Monitoring View should display the text message "Error: Could not retrieve comments from AI." if automatic AI comment generation fails.
- AI comments should be generated when there are no incomplete tasks to display.
#### MISC
- We need the rough-ins for nice-to-have features.
- The nice-to-have features are highly likely to be implemented. But the MVP features are selected to ensure a high project success rate.
- We can add more enhancement features later on.
- Use the Markdown file in the project repository as the single source of truth.  Treat the Google Docs as old archived information.
- User authentication features (sign-up, login, and log-off) are required for the MVP. 
- Public holiday warnings would be based on the selected country and not at a specific province/state level. 
- Each authenticated user should have a private task list, i.e., all accounts would ***NOT*** share the same tasks. 
- Task identifiers would be unique only within each user's account. However, by combining the unique IDs of the tasks and the unique IDs of the users, the combined unique ID pairs would be unique across the entire application.
- In the monitoring view, overdue tasks should always be ordered by due date and then title, regardless of the selection and order algorithms selected for the non-overdue tasks.
- In the Monitoring View, the suggested daily workload field display for incomplete tasks due today or earlier should be `OVERDUE`.
- If the public holiday API fails and no cached data is available, the Monitoring View should display a pop-up message in the Monitoring View, saying "Unable to Retrieve Holiday Data." This should happen whenever the public holiday needs to be displayed in the Monitoring View, but the API retrieval fails. However, the task display and automatic AI comment generation still proceed.
- There are no additional username or password validation rules.  
- Monitoring View, including everything displayed there, would not be refreshed even if it is open at midnight.
- For local storage failures:
  - For storage retrievals, display an error message "WARNING: Local-storage failure. Unable to properly display information." All the views would be displayed as they were before the local storage retrievals happened.
  - For storage writes, display an error message "WARNING: Local-storage failure. Unable to properly save information." All the views would be displayed as they were before the local storage writes happened.
  - Failed local-storage writes must leave stored data, committed in-memory state (including ID counters), and views unchanged, except for the required warning. Use SQL transactions and publish in-memory changes only after a successful commit. Use a minimal Memento and follow SOLID and Clean Architecture.
- Holiday caching would persist across application restarts.
- For holiday data, "subsequent runs will not repeat requests" only applies to the same data already requested.  When a task requires holiday information for a country or year that has not been cached, new holiday data would be requested.

---

## User Story 1 — Create Academic Tasks (Led by Eva Verkhovsky)

### User Story

As a student, I want to create academic tasks with deadlines and workload estimates so that I can organize my coursework and plan my time effectively.

### Acceptance Criteria

1. The user can create a task by providing a title, description, and deadline.
2. The user can specify the estimated number of hours required to complete the task, defaulting to 10 hours if unspecified.
3. The user can specify the task's difficulty, defaulting to Average if unspecified.
4. The system validates task information before saving and prevents invalid task entries.
5. Each task is assigned a unique identifier and a default initial completion progress of 0%. The student may override the default completion progress.
6. Tasks are saved in persistent storage and remain available after the application is restarted.
7. When a Monitoring View is opened/reopened, it is able to retrieve the latest task information, including newly created tasks.

---

## User Story 2 - Manage Tasks and Completion Progress (Led by Xia Rao) 

### User Story

As a student, I want to be able to edit existing tasks, update their completion progress, and delete tasks I no longer need so that my task information accurately reflects my current academic workload.

### Acceptance Criteria

1. The user can select an existing task and update its title and description.
2. The user can update the task's deadline, estimated total hours, and difficulty.
3. The user can update the task's completion percentage from 0% to 100% (this should be an integer value). The system rejects values outside this range.
4. The user can mark a task as completed, setting its completion percentage to 100%.
5. The system validates edited task information before saving. Invalid changes display an error message and leave the saved task unchanged.
6. The user can delete an existing task after confirmation. Canceling the deletion leaves the task unchanged.
7. All successful updates and deletions are saved locally and remain reflected after the application is restarted.
8. When a Monitoring View is opened/reopened, it is able to retrieve the latest task information and excludes deleted tasks.

---

## User Story 3 - View Upcoming Deadlines and Holiday Warnings (Led by Lufei Zhang)

### User Story

As a student, I want to view my tasks in deadline order and receive warnings when tasks are overdue or due on a public holiday so that I can identify the deadlines and plan my work accordingly.

### Acceptance Criteria
1. In the default due-date mode, the Monitoring View displays all incomplete overdue tasks first, followed by up to three incomplete, non-overdue tasks with the earliest due dates. Overdue tasks do not count toward the limit of three. If fewer than three eligible upcoming tasks exist, all eligible upcoming tasks are displayed.
2. The system selects the upcoming tasks by earliest due date and then sorts the selected tasks by due date, earliest first. Task title breaks ties during both selection and sorting.
3. The system can identify overdue tasks that remain incomplete.
4. The system can always display overdue tasks at the top.
5. The system can apply the task-title tie-breaker when deadlines are equal.
6. The system can integrate the Nager.Date Public Holiday API to detect deadlines falling on public holidays.
7. Externally, the system should display overdue warnings and any applicable public-holiday warnings to the tasks listed in the Monitoring View.
8. Whenever the Monitoring View is opened/reopened, it should use the latest state to select and sort the tasks, and display them. 
9. Tasks that are 100% complete should never be included in the tasks listed in the Monitoring View.
10. The system can expose holiday-warning functionality for reuse in User Story 4.

---

## User Story 4 - Monitoring View and Prioritize Today's Tasks and Calculate Suggested Daily Workload (Led by Anjie Zhou)

As a student, I want to be able to have a suggested prioritization of today's tasks using the suggested daily workload, so that I can plan what to study based on the information.

### Acceptance Criteria
1. Select the top three incomplete, non-overdue tasks using hours per day.
2. The system can calculate remaining workload per task.
3. The system can calculate the days available to work, excluding today and the due date.
4. The system can calculate suggested daily workload per task in hours per day
5. When a task is due tomorrow:
  - Internally, the system would assign it a suggested daily workload of positive infinity per day to be used for the ranking calculation.
6. The system can select the top three tasks first, then sort those selected tasks by hours per day, descending.
  - The user would be able to choose this selection and sorting algorithm in the Monitoring View and display the tasks selected and sorted using this algorithm.
  - Externally, the system would display the suggested daily workload per day.
  - For the task due tomorrow, instead of displaying the suggested daily workload, it would display the text "URGENT".
7. The system would break ranking ties using the deadlines, i.e., whichever has the earlier deadline would be ranked higher, followed by task title.
8. The system would always select every overdue task above the three selected tasks, without counting overdue tasks toward the limit of three.
  - The overdue tasks would be handled and displayed by User Story 3. This criterion is to clarify that the selection and sorting of the tasks should ***NOT*** include these overdue tasks.
9. The system would display suggested daily workload per task in hours per day, overdue warnings, and any applicable public-holiday warnings.
10. Whenever the Monitoring View is opened/reopened, it should use the latest state to select and sort the tasks, and display them. 
11. Tasks that are 100% complete should never be included in the tasks listed in the Monitoring View.
12. Have an architecture design that can allow future developers to add new selection and sorting algorithms easily.

---

## Use Cases

### Story 1

#### Sub Case 1A Name

- Create a new academic task.

##### Primary actor

- The user creating an academic task.

##### Preconditions

- The application is running, and the window for both task creation and task editing is open.
##### Trigger

- The user chooses to create a new academic task.

##### Success outcome

- A new academic task is successfully created, saved locally, restored when the application restarts, and reflected when the Monitoring View is opened or reopened.

##### Main success scenario

1. The user requests to create a new academic task.
2. The system displays the task creation form specific to the logged-in user.
  - The user enters the task title, description, and deadline.
  - The user optionally enters the estimated number of hours required to complete the task. If unspecified, the system defaults to 10 hours.
  - The user optionally selects a difficulty level. If unspecified, the system defaults to Average.
    - There would only be these three exact choices for the user to select for the difficulty level. i.e., the user cannot just type in a string. 
  - The user optionally enters the completion progress. If unspecified, the system defaults the completion progress to 0%.
3. The user submits the task information.
4. The system validates the entered information.
5. The system assigns the task a unique identifier.
6. The system saves the new task locally in persistent storage.
7. The system confirms that the task has been successfully created. 

##### Extensions
- If the estimated number of hours is not a positive number, or the completion rate percentage is not a number between 0 and 100 percent, inclusive, the system displays an error message and requests a valid value.
- If the task deadline is invalid or missing, the system displays an error message and prevents the task from being saved.
- If the user cancels task creation, the system does not save the task.
  - The system pops up a window to let the user confirm the cancellation.
  - The system discards the unsaved task to be created, and the use case ends.

#### Sub Case 1B Name

- Allow the user to log in to the app

##### Primary actor

- The user logging in. 

##### Trigger

- The user chooses to log in on the welcome screen instead of signing in.

##### Success outcome

- The user logs in successfully. 

##### Main success scenario

1. The user requests to log in to the app. 
2. The system displays the login screen to the user.
3. The user enters the username and password and clicks on the login button.
4. The system checks the information entered by the user against the list of users stored in the system.
5. The system confirms that the user information found matches what is in the system.
6. The user is logged into the system. 
7. The system sends a confirmation message that the user is now logged in.

##### Extensions
- If the username or password doesn't match, the system displays an error message. 
- If the user cancels login, the system does not save the login information.
  - The system pops up a window to let the user confirm the cancellation.
  - The system discards the unsaved login information, and the use case ends.

### Story 2

#### Sub Case 2A Name
- Edit Task information and completion progress

#### Primary actor
- The user editing the tasks

#### Preconditions
- The application is running.
- There is at least one task in the system.

#### Trigger
- The user chooses to edit an existing task.

#### Success outcome
- The valid changes are saved locally under the same task identifier, are restored when the application restarts, and are reflected when the Monitoring View is opened or reopened.

#### Main success scenario
- The user selects an existing task to edit.
    -  The task is specific to the user logged in. 
- The system displays its current title, description, deadline, estimated total hours, completion progress, and difficulty. 
- The student modifies one or more fields.
- The student asks to save the changes. 
- The system validates the edited information. 
    - There would only be these three exact choices for the user to select for the difficulty level. i.e., the user cannot just type in a string. 
- The system saves the updated task locally, preserving its identifier and other unchanged fields. 
- The system displays the updated information and a confirmation message that it was saved.

#### Extensions
- The entered information is invalid.
  - The number entered for completion progress should be between 0 and 100 percent, inclusive, and the number of hours should be positive. If not, the system identifies the invalid fields and leaves the saved task unchanged.
  - If the task deadline is invalid or missing, the system displays an error message and prevents the task from being saved.
  - The student returns to the editing page to correct the information or cancels editing.
- The student cancels the editing.
  - The system pops up a window to let the user confirm the cancellation.
  - The system discards the unsaved changes.
  - The saved task remains unchanged, and the use case ends.

#### Sub Case 2B Name
- Deletes the task

#### Primary actor
- The user asks to delete an existing task.

#### Preconditions
- The application is running.
- There is at least one task in the system.

#### Trigger
- The user chooses to delete an existing task.

#### Success outcome
- The task is deleted from local storage, remains deleted after restarting the application, and is excluded from subsequent Monitoring View results.

#### Main success scenario
- The user selects an existing task and asks to delete it.
    -  The task is specific to the user logged in. 
- The system identifies the selected task and asks for confirmation
- The student confirms the deletion.
- The system deletes the task from local storage.
- The system removes the task from the displayed task list, from the persistent data storage, and confirms the deletion.

#### Extensions
- The student cancels the deletion
  - The system closes the confirmation prompt.
  - The task remains unchanged, and the use case ends.

#### Sub Case 2C Name

- Allow the user to sign up a new user for the app

##### Primary actor

- The user signing up. 

##### Trigger

- The user chooses to sign up on the welcome screen instead of logging in.

##### Success outcome

- The user signs up successfully. 

##### Main success scenario

1. The user requests to sign up as a new user of the app. 
2. The system displays the sign-up screen to the user.
3. The user enters the username, password, and country and clicks on the sign-up button.
4. The system checks the information entered by the user against the list of users stored in the system.
5. The system confirms the user is not already in the system.
6. The user information is added to the system. 
7. The system sends a confirmation message that the user is now signed up.
8. The system displays the login screen to the user. 

##### Extensions
- If the username already exists, the system displays an error message. 
- If the user cancels sign-up, the system does not save the sign-up information.
  - The system pops up a window to let the user confirm the cancellation.
  - The system discards the unsaved sign-up information, and the use case ends.

### Story 3

#### Name
- View upcoming deadlines and public holiday warnings.

#### Primary actor
- The user viewing the tasks.

#### Preconditions
- The Monitoring View window is activated.

#### Trigger
- The user opens the Monitoring View window, or the Monitoring View window is already open and the user requests to select and sort tasks by due date.

#### Success outcome
- All incomplete overdue tasks are displayed first, followed by up to three incomplete, non-overdue tasks with the earliest deadlines, ordered by deadline and then task title. Overdue tasks do not count toward the limit of three. Applicable overdue warnings and public-holiday warnings are displayed.

#### Main success scenario
1. The user opens the Monitoring View window, or the Monitoring View window is already open and the user requests to select and sort tasks by due date.
2. The system retrieves all the tasks stored inside the system.
    -  The tasks retrieved are specific to the logged-in user. 
3. The system identifies all incomplete tasks whose deadlines have passed, including tasks due today, as overdue and displays them at the top separately.
4. From the remaining incomplete, non-overdue tasks, the system selects up to three tasks with the earliest deadlines, breaking selection ties by task title. It then sorts the selected tasks by deadline, earliest first, followed by task title, and displays them below all incomplete overdue tasks. If fewer than three eligible upcoming tasks exist, all eligible upcoming tasks are selected and displayed.
5. The system retrieves public holiday information from the Nager.Date Public Holiday API and checks whether the deadline of each task falls on a public holiday.
    - The initial result will be cached, and subsequent runs will not repeat requests to the API. 
    -  The holidays retrieved are country-specific to the user logged in. 
6. The system displays an overdue warning beside each overdue task and a public holiday warning beside each task whose deadline falls on a public holiday.
7. The system makes the holiday-warning information available for reuse by Story 4 through an abstract interface.

#### Extensions
- NONE

### Story 4

#### Sub Case 4A Name
- Turn on Monitoring View

##### Primary actor
- The user viewing the tasks.

##### Preconditions
- The application is running. 

##### Trigger
- The user requests to activate the Monitoring View. 

##### Success outcome
- The Monitoring View window is activated and allows the user to trigger the Story 3 use case, including requests for different ways to select and sort the tasks. 

##### Main success scenario
1. The user requests to activate the Monitoring View.
2. The Monitoring View window is displayed and supports the functionality of the Story 3 use case through an abstract interface. 

#### Sub Case 4B Name
- Prioritizing today's tasks using the suggested daily workload.

##### Primary actor
- The user viewing the tasks.

##### Preconditions
- The application is running, and the Monitoring View is open. 

##### Trigger
- The user requests to prioritize today's tasks using the suggested daily workload.

##### Success outcome
- The selected and sorted tasks are displayed in the Monitoring View according to the suggested daily workload.

##### Main success scenario
1. The user requests to prioritize the tasks in the Monitoring View using the suggested daily workload algorithm.
2. The system retrieves all the tasks stored inside the system.
    -  The tasks retrieved are specific to the logged-in user. 
3. The system finds all the tasks ***NOT*** overdue ***AND*** that have ***NOT*** been completed, as the overdue tasks would always be displayed at the top separately.
4. The system sorts the tasks using the suggested daily workload, with the task requiring the greatest workload listed first.
5. The system selects the top three tasks (or up to three tasks, if there are fewer than three tasks), and they are already sorted in the right order to be displayed.
6. These selected and sorted tasks are displayed in the Monitoring View according to the sorted order.

#### Sub Case 4C Name

- Allow the user to log off the app

##### Primary actor

- The user logging off. 

##### Trigger

- The user chooses to log off on the main app screen.

##### Success outcome

- The user logs off successfully. 

##### Main success scenario

1. The user requests to log off the app. 
2. The system displays a confirmation window for the user to confirm.
3. The user confirms the action.
3. The user logs off the system. 
4. The system displays the welcome screen to the user.
5. The system sends a confirmation message that the user is now logged off.

##### Extensions
- If the user selects Cancel or closes the logout confirmation dialog:
  - The system closes the dialog without logging the user off.
  - The user remains logged in on the Base View.
  - No additional confirmation is displayed, and the use case ends.

### Story 5

- The following sub-cases supplement Stories 1–4 with the missing nice-to-have features and required scenarios.
- The stories below exist due to the nice-to-have features added, plus filling logical gaps in the above stories.

#### Sub Case 5A Name

- Prioritize tasks by difficulty.

##### Primary actor

- The authenticated user viewing the Monitoring View.

##### Preconditions

- The Monitoring View is open.

##### Trigger

- The user chooses difficulty for both task selection and task ordering.

##### Success outcome

- All incomplete overdue tasks are displayed first, followed by up to three incomplete, non-overdue tasks selected and ordered by difficulty, with the default sorting by due date algorithm as a tiebreaker. 

##### Main success scenario

1. The system retrieves the logged-in user's tasks.
2. The system separates incomplete overdue tasks from incomplete, non-overdue tasks.
3. From the non-overdue tasks, the system selects up to three tasks by difficulty, with Difficult before Average and Average before Easy.
4. Selection ties are broken by earlier deadline, followed by task title.
5. The selected tasks are ordered using the same difficulty ranking and tiebreakers.
6. All incomplete overdue tasks are displayed above the selected tasks, ordered by deadline and then title.
7. The system applies the workload, holiday-warning, and automatic AI-comment behavior described below.

##### Extensions

- If fewer than three eligible upcoming tasks exist, all eligible upcoming tasks are selected.
- Empty results and completed tasks are handled as described in Sub Case 5D.

#### Sub Case 5B Name

- Choose task selection and task ordering independently.

##### Primary actor

- The authenticated user viewing the Monitoring View.

##### Preconditions

- The Monitoring View is open.

##### Trigger

- The user chooses an algorithm for selecting upcoming tasks and an algorithm for ordering the selected tasks.

##### Success outcome

- The Monitoring View displays upcoming tasks selected using one chosen algorithm and ordered using the other chosen algorithm.

##### Main success scenario

1. The user independently chooses a selection algorithm and an ordering algorithm. Each choice supports:
   - Due date.
   - Difficulty.
   - Suggested hours to work per day.
2. The system retrieves the logged-in user's tasks and identifies the incomplete, non-overdue tasks.
3. The system selects up to three eligible tasks using the selection algorithm.
4. The system orders those selected tasks using the ordering algorithm.
5. During both selection and ordering:
   - Due date ranks earlier deadlines first.
   - Difficulty ranks Difficult before Average and Average before Easy.
   - Suggested hours per day ranks larger values first.
   - Ties are broken by earlier deadline, followed by task title.
6. The system displays all incomplete overdue tasks above the selected tasks. Overdue tasks remain ordered by deadline and then title, independently of both choices.
7. The resulting display replaces the previous mode in the same Monitoring View.
8. The system applies the workload, holiday-warning, and automatic AI-comment behavior described below.

##### Extensions

- The selection and ordering algorithms may be the same or different.
- If fewer than three eligible upcoming tasks exist, all eligible upcoming tasks are selected.
- Changing the ordering algorithm orders the tasks chosen by the selection algorithm; it does not substitute a different selection algorithm.

#### Sub Case 5C Name

- Automatically generate AI comments for the displayed tasks.

##### Primary actor

- The authenticated user viewing the Monitoring View.

##### Trigger

- The Monitoring View opens or reopens, or its task selection or ordering changes.

##### Success outcome

- An AI comment covering the displayed tasks is shown alongside them in the Monitoring View.

##### Main success scenario

1. The system determines the tasks and their display order.
2. The system adds the displayed task list to the Markdown prompt template, preserving the display order.
3. The list includes all displayed overdue tasks followed by the selected upcoming tasks.
4. The system submits the resulting prompt to AI.
5. The system retrieves the generated comment and displays it in the Monitoring View.

##### Extensions

- If only overdue tasks are displayed, the prompt includes those tasks.
- If there are no incomplete tasks to display, the system still generates an AI comment using the empty task list.
- If automatic AI comment generation fails, the Monitoring View displays the exact message:
  - `Error: Could not retrieve comments from AI.`
- Failure to retrieve holiday data does not prevent automatic AI comment generation.

#### Sub Case 5D Name

- Apply the complete Monitoring View rules and handle boundary cases.

##### Primary actor

- The authenticated user viewing the Monitoring View.

##### Trigger

- The user opens or reopens the Monitoring View, or requests a different selection or ordering mode.

##### Success outcome

- The Monitoring View consistently applies completion filtering, overdue classification, ranking, daily workload display, holiday warnings, and automatic AI comments.

##### Main success scenario

1. The system retrieves the logged-in user's task information for the requested display.
2. Tasks with completion progress of 100% are excluded.
3. All remaining tasks due today or earlier are classified as overdue.
4. Every incomplete overdue task is displayed above the upcoming tasks, ordered by deadline and then title. These tasks do not count toward the upcoming-task limit of three.
5. Up to three incomplete tasks due after today are selected and ordered using the requested algorithms. The default mode selects and orders by due date.
6. The suggested daily workload field is displayed for every listed task, regardless of the selected mode:
   - For an incomplete task due today or earlier, display `OVERDUE`.
   - For an incomplete task due tomorrow, use positive infinity internally for workload ranking and display `URGENT`.
   - For a task due later, calculate remaining hours as `estimated hours × (100 − completion percentage) / 100`.
   - Calculate available working days as the number of calendar days that sit between today and the deadline, excluding both today and the deadline.
   - Use `BigDecimal` for daily workload calculations. Display the remaining hours divided by the available working days, rounded to exactly one decimal place in hours using `RoundingMode.HALF_UP` (for example, `2.0`).
   - Rank workloads using exact, unrounded values, even when displayed values match. Break equal-workload ties by earlier deadline, followed by case-insensitive task title.
7. The system checks applicable public-holiday warnings for every displayed task, including overdue tasks.
8. The system automatically generates AI comments as described in Sub Case 5C.

##### Extensions

- If fewer than three eligible upcoming tasks exist, all eligible upcoming tasks are displayed.
- If no eligible upcoming tasks exist but incomplete overdue tasks exist, only the overdue tasks are listed.
- If no incomplete tasks exist, no tasks are listed, and automatic AI comment generation still occurs.
- Reopening the Monitoring View uses the latest task information, including saved changes and deletions.
- An open Monitoring View does not refresh merely because midnight occurs. Its displayed tasks, workload values, warnings, and AI comments remain unchanged at that boundary.

#### Sub Case 5E Name

- Apply the complete task validation rules during creation and editing.

##### Primary actor

- The authenticated user creating or editing a task.

##### Trigger

- The user submits a new task or changes to an existing task.

##### Success outcome

- Only valid task information is saved.

##### Main success scenario

1. The system applies the creation defaults from Story 1 where applicable.
2. The system validates the task information:
   - The title is neither null nor an empty string.
   - The description is not null; an empty description is allowed.
   - The deadline is present and valid. Today and past dates are allowed.
   - Estimated hours are positive.
   - Completion progress is an integer from 0 through 100, inclusive.
   - Difficulty is one of Easy, Average, or Difficult and is not null.
3. The task is associated with its owning user's identifier, which cannot be zero.
4. Task creation and field updates enforce the entity validation requirements specified in `Entities.puml`.
5. The system saves valid information using the existing creation or editing use case.
6. Editing preserves the task's identifier and the owning user's identifier.

##### Extensions

- Invalid information is rejected before saving, and the system identifies the invalid fields.
- A fractional completion percentage is rejected even if it is numerically between 0 and 100.
- Rejected creation does not save a task.
- Rejected editing leaves the saved task unchanged.

#### Sub Case 5F Name

- Mark a task as completed and reflect subsequent progress changes.

##### Primary actor

- The authenticated user managing an existing task.

##### Preconditions

- The task belongs to the logged-in user.

##### Trigger

- The user marks the task as completed or edits its completion percentage.

##### Success outcome

- The completion change is saved and is reflected when the Monitoring View is opened or reopened.

##### Main success scenario

1. The user selects an existing task.
2. The user marks it as completed, setting its completion progress to 100%.
3. The system saves the change while preserving the task's identifiers.
4. The saved completion progress remains available after an application restart.
5. When the Monitoring View is opened or reopened, the completed task is excluded, including when its deadline is today or in the past.

##### Extensions

- A task may also be created with an initial completion progress of 100%; it is saved but excluded from the Monitoring View.
- Completion does not delete the task. The existing editing and deletion use cases remain applicable.
- If the user later edits a completed task to a valid progress value below 100%, it becomes eligible for the Monitoring View again, subject to the overdue and selection rules.
- Invalid progress and failed storage writes are handled by Sub Cases 5E and 5J.

#### Sub Case 5G Name

- Preserve private account data and task identifiers across sessions.

##### Primary actor

- The user signing up, logging in, or managing their tasks.

##### Trigger

- The user creates an account, logs in after a previous session, or creates a task.

##### Success outcome

- Each account retains its own tasks, country, and task identifier sequence across sessions and application restarts.

##### Main success scenario

1. During sign-up, the user supplies a username, password, and country.
2. Country choices use ISO 3166-1 alpha-2 codes and include a comprehensive list rather than only the examples shown in `Entities.puml`.
3. The system applies the documented duplicate-username check without introducing additional username or password validation rules.
4. A successfully registered account receives a unique user identifier, and its next task identifier is initialized to 1.
5. The account information is saved so that the account remains available for later login.
6. On successful login, the system restores the user's country, owned tasks, and persisted next task identifier.
7. Task creation uses that user's task factory and saves the updated next task identifier with the new task.
8. Task identifiers are unique within the account. The owning user identifier and task identifier together identify a task across the application.
9. Task creation, retrieval, editing, deletion, and monitoring operate on the logged-in user's tasks.
10. After logging off and logging into another account, the application uses that account's data.

##### Extensions

- Different users may have tasks with the same task identifier.
- Logging in or restarting the application does not reset an existing account's task identifier counter.
- Failed writes leave identifier counters unchanged, as described in Sub Case 5J.
- Failed account or task retrieval follows Sub Case 5I.

#### Sub Case 5H Name

- Reuse persistent holiday data and handle unavailable holiday information.

##### Primary actor

- The authenticated user viewing the Monitoring View.

##### Trigger

- The Monitoring View needs holiday information for a displayed task's deadline.

##### Success outcome

- Applicable country-level holiday warnings are displayed using cached or newly retrieved data.

##### Main success scenario

1. The system identifies the logged-in user's country and the years needed for the displayed task deadlines.
2. For each required country and year, the system checks whether the holiday data has already been cached.
3. Available cached data is reused without repeating the API request, including after an application restart.
4. For required country or year data that has not been cached, the system requests the data from the Nager.Date Public Holiday API.
5. Successful results are cached persistently. A successfully retrieved result with no holiday dates is also retained as retrieved data.
6. The system checks each displayed task's deadline against the relevant country-level holiday dates and displays applicable warnings.
7. The same holiday-warning functionality is available to all Monitoring View modes through the required abstract interface.

##### Extensions

- Holiday warnings use the selected country, without province-specific or state-specific selection.
- When a required API retrieval fails, and no cached data is available for that country and year, the Monitoring View displays a pop-up containing the exact message:
  - `Unable to Retrieve Holiday Data.`
- This warning is displayed whenever required holiday information cannot be retrieved under that condition.
- Task display and automatic AI comment generation still proceed after the API failure.
- Local holiday-cache retrieval or write failures follow the local-storage rules in Sub Cases 5I and 5J.

#### Sub Case 5I Name

- Handle local-storage retrieval failures without changing the displayed views.

##### Primary actor

- The user performing an action that requires local data.

##### Trigger

- A local-storage retrieval fails during any applicable use case.

##### Success outcome

- The user receives the required warning, and all views retain their appearance from before the retrieval attempt, except for that warning.

##### Main scenario

1. The system attempts to retrieve locally stored information, such as account data, tasks, identifier counters, or cached holiday data.
2. The retrieval fails.
3. The system displays the exact error message:
   - `WARNING: Local-storage failure. Unable to properly display information.`
4. All views remain as they were before the retrieval attempt, except for the required warning.
5. Partially retrieved information is not presented as a successful result.

#### Sub Case 5J Name

- Handle local-storage write failures without committing partial changes.

##### Primary actor

- The user performing an action that requires a local write.

##### Trigger

- A local-storage write fails during any applicable use case.

##### Success outcome

- Stored data, committed in-memory state, identifier counters, and views remain unchanged, except for the required warning.

##### Main scenario

1. The system prepares a change, such as account creation, task creation, task editing, task deletion, or a holiday-cache update.
2. The related storage changes are performed within a SQL transaction.
3. The write fails.
4. The transaction is rolled back, leaving the previously stored data unchanged.
5. The system does not publish the proposed in-memory changes. The previously committed state, including identifier counters, remains unchanged.
6. The system displays the exact error message:
   - `WARNING: Local-storage failure. Unable to properly save information.`
7. All views remain as they were before the write attempt, except for the required warning.

##### Implementation constraint

- Use SQL transactions, publish in-memory changes only after a successful commit, and use a minimal Memento while following SOLID and Clean Architecture.

#### Sub Case 5K Name

- Navigate between the main application screens.

##### Primary actor

- The user navigating the application.

##### Trigger

- The user logs in successfully, opens a task or monitoring screen, or returns to the base screen.

##### Success outcome

- The navigation paths in the README's main UI flow chart are available.

##### Main success scenario

1. Successful login leads to the base screen.
2. From the base screen, the user can open task creation, task editing, or the Monitoring View.
3. The user can return to the base screen from each of those screens.
4. Canceling task creation or editing follows the corresponding confirmation and discard behavior already specified in Stories 1 and 2.
5. Logging off follows Subcase 4C and returns the user to the welcome screen after confirmation.

---

## Entities
- See the file in `Entities.puml`. 

---

## API Usage

**API Name:** 
Nager.Holidays

**Documentation:** 
- A high-level overview and quick-start guide [https://nagerholidays.com/api]
- Detailed technical documentation [https://nagerholidays.com/scalar/#community-api-v4/description/introduction]

**How it is used in the program:**
- The program uses the `Nager.Date` Public Holiday API to retrieve public holiday information. 
- It checks whether academic task deadlines fall on public holidays and displays holiday warnings beside affected tasks in the Monitoring View. 
- The API results are cached to avoid repeated requests.

---

## Implementation decisions
- The UI will be implemented using Java Swing.
- The database will be implemented with SQL.

---

## User Manual

### Main UI flow chart
- This is a high-level flow chart, and it might not capture all of the detailed flow.
- The flow chart is described in a business user sense and might use more business-friendly terms.

```mermaid
graph TD
  welcome["Welcome"]
  login["Login"]
  signup["Signup"]
  base["Base"]
  createTask["Create Task"]
  editTask["Edit Task"]
  monitoring["Monitoring"]

  welcome --> signup
  signup --> login

  welcome --> login
  login --> base
  base --> welcome

  base --> createTask
  createTask --> base

  base --> editTask
  editTask --> base

  base --> monitoring
  monitoring --> base
```

---

## Implementation Decisions
- Use a local SQLite database through JDBC behind small repository interfaces in the Use Case layer. Save related changes transactionally and publish in-memory changes only after a successful SQL database transaction commit.
- Use small repository interfaces in the Use Case layer, implemented with SQLite/JDBC in the Frameworks and Drivers layer. Save each operation's related data and counters in a single SQL transaction, use existing Entity Mementos to restore counter state on failure, and publish in-memory changes only after the SQL transaction commits successfully.
- Use one Gemini API adapter behind a dedicated Use Case interface. Configure credentials and the model through environment variables, inject the Markdown prompt template, and handle AI failures with the required error message.

---

## Future Bugfixes
### Defer the following reference-date issue as a low-priority bug, following the business user's decision.
- **Workload sorting uses an independently captured date.**
- `SortingBySuggestedHoursToWorkPerDayStrategy.java:21` calls `LocalDate.now()` internally, whereas overdue classification and workload calculation accept a supplied date. When the required workload mode is integrated, an execution crossing midnight could classify a task as upcoming and then have the comparator reject it as overdue. Allow the comparator to receive the same reference date used throughout that monitoring execution.

