# Daynest behaviour

**Today** shows a local date, remaining or logged energy, macros, four meal groups and water. When the total exceeds the goal, show the overage. Do not imply that a blank target is zero. Unknown nutrition is displayed as a dash. The calendar offers today and the previous six local dates.

**Diary** lets people create, edit, move and remove servings, then save all entries from a meal section as a named recipe with a yield. A user may leave macros blank. If any item lacks a value, the corresponding total is unknown. Store snapshots so changing one day cannot change another.

**Meals** offers reusable combinations and recent foods. Search by meal, ingredient or food name. Logging a fraction of a recipe scales each ingredient by logged servings divided by yield. Round only for display. For a recipe totalling 250 kcal across two servings, logging half a serving adds 62.5 kcal.

**Goals** stores editable calorie, macro and hydration targets. Optional GLP-1 support highlights protein and water and offers a daily appetite check-in. Enabling support leaves the user's targets unchanged. No dosing or medication-based goal advice.

**Adaptive layout** uses one primary surface on small windows. At 720 dp or wider show paired content. At 1000 dp or wider with enough height, offer rail navigation. Separating folds take precedence over width thresholds. Check both flat and folded windows, text scaling and keyboard access.

**Barcode catalog** opens from Meals and an empty food form. Create, find, correct and remove products offline. Keep the barcode fixed when editing. Use the label basis to scale the amount at logging time. Review imports first and never overwrite an existing record. The [portable catalog](catalog.md) contains products only and can be transferred through a local file. Do not include diary entries, personal goals or check-ins.

**[On-device scanning](scanning.md)** offers live barcode lookup, English nutrition label capture and local files on Android 9 and later. Keep leading zeros. A matching product opens serving review and an unknown code opens an editable draft. Only fill blank fields. Ask the user to confirm the serving basis, review all values and save explicitly. Allow manual input at all times. No remote lookups or SDK metrics. Check network behaviour separately from offline operation.

## Roadmap

[Personal stats and goal suggestions](https://trello.com/c/ONChUoTU/7-add-optional-personal-stats-and-daily-goal-suggestions) are planned for Daily Goals. Keep the diary and manual targets usable without a profile. Ask for age in years, height, current weight, activity level and whether the person wants to maintain, gain or lose weight. Support metric and imperial units. Keep gender optional. If an equation uses sex, explain it separately and never infer a value from gender. Store the profile locally and allow editing and deletion. Keep it out of catalog exports.

Before implementing estimates, review and document the method, its intended population and its limitations. Use the [NIDDK Body Weight Planner](https://www.niddk.nih.gov/bwp) as a reference for adult inputs. Preview estimated calories and any supported nutrient suggestions alongside current goals. Let the user edit and apply them explicitly. Changing profile values, GLP-1 support or check-ins must leave saved targets alone.
