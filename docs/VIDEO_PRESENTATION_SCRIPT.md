# Video Presentation Runbook (English, under 10 minutes)

This recording plan follows the course requirement: explain the problem, identify and justify the design patterns, demonstrate the running system, and have all three members present their own part. Target length: **about 9 minutes**. Keep the actual recording under 10 minutes, including transitions.

## Before recording (not part of the video)

1. Use Java 21 and run `./mvnw clean package`, then start `java -cp target/classes com.restaurant.app.Main`.
2. Rehearse with the exact current `main` build. The app is an English-language CLI; the narration must also be in English.
3. Use one continuous application session. Keep the terminal text large enough to read, hide notifications, and do not show credentials or personal data.
4. Prepare a one-item customer order and the recovery comparison before recording so task IDs and the chosen plan are visible. Do not read a task/order ID from an older run: IDs are generated at runtime.
5. The numeric forecasts are estimates from the current sample orders and assumptions. Read the figures shown on screen; do not present them as measured restaurant results or guaranteed improvements.

## Timed recording plan

| Time | Speaker | On-screen action | What to say (English) |
|---|---|---|---|
| 0:00–0:35 | Member 1 | Show the title/main menu. | “Restaurants can face delays when a kitchen station slows down or stops. A fast queue policy can also make one table receive its dishes far apart. Our project lets a manager rehearse a disruption, compare recovery plans, and approve a plan before it changes the live kitchen.” |
| 0:35–2:00 | Member 1 | Select **Customer ordering**. Add one Cheeseburger, select **Extra Cheese**, finish add-ons, set quantity to 1, and confirm for a table. Point out the final item and price in the order/cart output. Return to the main menu. | “The Decorator pattern adds the selected extra cheese behavior and price around a menu item without creating a subclass for every combination. The Builder validates and assembles the completed order. The trade-off is extra wrapper and builder classes, but order construction rules stay in one place.” |
| 2:00–3:40 | Member 2 | Select **Kitchen operations** and show the board. Choose `2` and enter the customer order’s grill task ID shown on this run. Choose `6` and advance the remaining duration displayed on the board (11 minutes for the current Cheeseburger + Extra Cheese example). Choose `3` and enter the same task ID to mark it ready. Choose `4` and enter the order ID shown on the board to deliver. Choose `9` to show command history. | “The kitchen receives the same order created in the customer workspace. State controls which order transitions are allowed, so an order cannot be delivered before it is ready. Command represents start, time advance, ready, and delivery as explicit actions and records their results. We pay for more command/state classes; in return, lifecycle rules and action handling are easier to inspect.” |
| 3:40–4:00 | Member 2 | Return to the main menu and choose **Load presentation orders**. | “We load repeatable sample orders so the disruption demo has waiting work across stations. These are in-memory examples, not real restaurant data.” |
| 4:00–6:35 | Member 3 | Open **Manager rehearsal and recovery**. Choose **Fryer out of service for 5 minutes**. Point to affected tasks, normal FIFO versus disrupted FIFO, and both strategy comparisons. Explain the “average wait” and “table gap” values shown. | “The Strategy pattern lets the same snapshot be evaluated with different queue goals. Load Balancing can improve average completion time while widening the ready-time gap between dishes from the same table. Table Synchronization prioritizes that table gap. These estimates depend on our sample orders and assumptions; neither strategy is an automatic universal winner.” |
| 6:35–7:25 | Member 3 | Choose to continue, select one listed plan, pause briefly on its reason and metrics, then confirm **Apply to the live kitchen?** with **Y**. | “The rehearsal itself is read-only. The proposal starts unapproved. The manager must select a plan and confirm before the approval service applies it; cancelling or declining leaves the live queue unchanged.” |
| 7:25–8:15 | Member 3 | Return to Kitchen operations. Show **Last recovery plan summary** and the station board with the outage and resulting queue order. | “This summary shows the scenario and the before-and-after queue. We can see that the chosen decision reached the same kitchen service used by ordering and kitchen operations.” |
| 8:15–8:50 | All three, one sentence each | Keep the relevant classes or output visible; no new menu navigation is needed. | Member 1: “Builder and Decorator keep order creation and menu customization composable.” Member 2: “State and Command make kitchen actions explicit and constrain order progression.” Member 3: “Strategy compares recovery policies while manager approval protects the live queue.” |
| 8:50–9:10 | Member 3 | Show the README or end on the project title. | “This prototype uses sample data and an in-memory session; it does not connect to a POS, payment system, or database. The goal is to make disruption decisions visible and explainable before applying them. Thank you.” |

## Recording acceptance check

- Keep the final uploaded video **under 10 minutes**, in English, and set YouTube visibility to **Unlisted**.
- Confirm all three members speak and each explains their own module/patterns.
- The live order ID, task ID, strategy names, and forecast values must come from the recording session itself.
- Show both the read-only rehearsal and the explicit approval boundary. Do not imply that the app predicts real-world outcomes or automatically chooses the best plan.
- Rewatch the uploaded video, confirm audio and screen text are clear, then put its link in the final submission.
