# Changelog

## v26.29.1

Procurements can be made for storage, several sizes at once, and one invoice can be given to several procurements. Attendance keeps the names of members who left. Member lists filter by the same rules that fill groups and tags, and private tags can build on other private tags. Values of many members are edited together in the member list or imported by name, also by groups that look after a field.

### New Features

- **Edit values of many members in the list.** "Edit values" turns the member list into a table of input fields, and all changes are saved together. One value can be set for several ticked members at once, and Enter moves to the next person in the same column. A value that does not fit, or that somebody else changed meanwhile, stays marked with the reason, while the others are saved. Whoever only looks after a field with editing gets input fields for just that field. On a phone, one field at a time is filled in for a list of names. A save over several members sends one notification instead of one per member, or one per hundred members for large saves.
- **Import values into existing members.** A list with a name per row fills fields, join dates and groups of members already in the organisation, and creates nobody. Names may be written in another order or only in part, such as "Müller, Hans" or "H. Müller". Rows that fit only partly or fit several members are matched by hand in the preview. The preview shows old and new value of every field, and existing answers are kept unless overwriting is switched on. It opens from the member list. Whoever only looks after a field with editing reaches just the fields their group looks after, and only the members those fields are asked of.

### Improvements

- **Spreadsheets in every import.** The member, team, quiz catalog and bank statement imports and creating appointments from a file read Excel (xlsx, xls) and OpenDocument (ods) files besides CSV. Where a file holds several sheets, the sheet to read is chosen.
- **Member import updates existing members.** The member and team import match each row to the members of the organisation and show it as new, present, possibly the same person or a former member. Each row is created, updated or skipped, and the import waits until every doubtful row is decided. A row with the name of an existing member but another email address is never created on its own, since accounts cannot be merged. Where nobody in the organisation fits, a person with the same full name, known from a shared organisation or association, can be asked to link their account instead of creating a second one.
- **One invoice for several procurements.** On the procurement page, several procurements can be selected and given one invoice at once, picked from the finances or uploaded into the invoice inbox. Its amount is split evenly as their prices, keeping a price set by hand.
- **Procurements for storage.** A procurement can be created without naming a member, to buy gear in advance, with several sizes, each with a quantity and a price per piece, entered at once, such as two in XL and one in L. Each piece becomes a procurement of its own and goes into the organisation's storage once it is fulfilled.
- **Member lists filter by a rule.** The member list and the inventory member list can be narrowed with the blocks and checks that fill groups and tags, such as age, membership length or a field's answer, replacing the previous choice of member types, groups and tags, and a saved filter keeps its rule. The association's member list offers the same filter with the member type and the association's own fields. Each tab of the member list shows how many people it holds and, while a filter stands, how many of them match.
- **Whom a field is asked of in the member list.** The list hatches the cells of fields a person is not asked, while a dash stands for an answer still missing. The column picker and the export show behind each field which kinds of member and groups it is asked of. Fields asked only of a group now have a column too.
- **Editing members as a group that looks after fields.** The edit page of a member now also shows the other fields the group may read, locked and marked as read-only. The member list offers the edit button in the row of every member with a field the group may edit.
- **Exporting the member list.** The CSV and PDF export writes first name and last name into a column each and holds exactly the chosen columns. Groups that look after a field can export it with the names of the members, without the right to export members. Fields they may edit can be changed in the file and imported again.
- **Appointment list for one group.** The exported appointment list can be narrowed to groups, tags and member types, for example for a plan of its own per group. It then holds the appointments whose sign-up names one of them, so an appointment for two groups is in both lists. A switch adds the appointments for everybody.
- **Holidays and breaks among the appointments.** The calendar of the appointments shows school holidays and other breaks as a bar with their name, and their days are striped. One-time appointments during a break now appear there too, as they do in the list. When creating several appointments at once, the table shows the breaks between the dates and marks dates inside a break. The holiday import adds the public holidays of the federal state, such as Whit Monday, besides the school holidays, and skips what is already entered.
- **Swapping content in batches of appointments.** When creating several appointments at once, two dates can trade their name and fields with the arrows beside the date or by dragging one onto the other. Dates and times stay in place. The name field uses the full width of its column.
- **Checking attendance on a phone.** Starting the attendance check scrolls to the buttons for present, absent and declined.
- **Private tags in the rules of private tags.** The rule of a private tag can check other private tags. A tag whose rule checks private tags stays private until they are removed from the rule.

### Fixes

- **Quoted cells in imported files were split.** When importing members, a cell in quotes holding a line break split its row in two, and when creating appointments from a file, a quoted cell holding the separator was split. In both cases values landed in the wrong columns. Such cells are now read as one.
- **Garbled umlauts in exported spreadsheets.** Excel showed umlauts and other special characters in a CSV export of the member list, of registrations, of event group sign-ups and attendance, and of lists exported in the browser as garbled characters. Every CSV export is now marked as UTF-8.
- **Fields missing from the member list and its export.** Fields asked only of guardians or trial members stayed empty in the member list, and the export left out their column with its header, even for administrators. Answers to fields not asked of ordinary members were not shown in the list either. Whoever may view members now reads every profile field in the list, the export and the rules, including those asked only of the team or the management, as on a member's page.
- **Pages opened by their address without the permission.** Pages the menu leaves out for lack of a permission, such as the settings of the profile fields, could still be opened by typing their address, although the server refused what they load or save. Their address now leads to the dashboard.
- **Members who left shown as numbers in attendance.** In the attendance report, members who had left the organisation appeared as a number instead of their name, and the printed attendance sheet left them out. Both now show them under the name they were known by when they left.
- **Members in batches of appointments.** When creating several appointments at once, fields asking for members offered nobody to pick. They now offer the members each field allows, for a single appointment and for all of them at once.
- **Colours lost when importing documents.** Coloured and highlighted text in a Word (docx) or OpenDocument (odt) file arrived without its colours in the wiki and in document templates. Text colours and highlights are now kept. Black and white text without a highlight stays plain, so it remains readable in the light and the dark theme. The colours Word gives every heading are left out, while a heading coloured by hand keeps its colour.
- **Appointment search left out the fields.** Searching the appointments found titles and descriptions only, although the search box promises field contents too. The answers of fields are now searched as well, members by their name. An answer given for a single date of a repeating appointment finds that date.
- **Weekday and columns of the exported appointment list.** The weekday column stayed empty for one-time and yearly appointments, and all columns had the same width whatever they held. The weekday is now shown for every date listed, and each column is as wide as its content.

## v26.29.0

Organisations keep their finances in Ember: accounts, bookings, invoices and budgets in one place. Members request reimbursements and pay their dues with a payment code for their banking app. Organisations join federation groups and share with the whole group instead of with each partner one by one. A quiz catalog can be played live on a projector, with everybody answering on their own phone.

### New Features

- **Finance accounts and bookings.** An organisation sets up holders and accounts, with treasurers and viewers per account, and can open an account to every member. Bookings carry a category and a payee and are numbered per account and year; transfers move money between two accounts. Each account shows its balance per financial year. A financial year may start in any month, and its bookings then carry both years in their number, such as 2026/27-0007. The new permission "Set up finances" covers all of this; bookings and balances are seen only by those who also read the account. The finance pages show each member only what their role in the finances reaches.
- **History of the finances.** Every change to the finances is recorded with who made it and when. The account page lists the changes with closed years and issued documents, and bookings, open items, invoices and reimbursements show their own history. A removed booking leaves a visible gap in the numbering with its old content. The year report lists the bookings changed or removed after their day.
- **Invoices.** Incoming and outgoing invoices are kept with the finances on one page with the tabs Inbox, Incoming and Outgoing, and new ones arrive in the inbox for checking, also from a mail rule that files attachments. E-invoices (ZUGFeRD, Factur-X, XRechnung) and the payment code printed on an invoice fill in number, dates, amount, VAT and bank details; values entered by hand are never overwritten. An e-invoice brings its line items, and one that arrives as XML only is shown laid out like the printed invoice. Each invoice shows the budget its payment counts against, and paying an incoming one shows a payment code for the banking app. An invoice can be paid in full or in part, and the list shows the open amount, as do the open items of invoices and dues on each account. Once paid in full, a PDF invoice gets a copy with a paid stamp, and an invoice with a payment is kept for ten years after the end of the financial year of its last payment.
- **Budgets and the finance overview.** Budgets are planned per financial year as a tree of frames and parts, each with expected spending, expected income and the balance of both. Owners divide their budgets further, and a switch marks where the bookings deviate from the plan. The finance overview opens with a member's own dues, reimbursements, bank details and donations. Below it follow readable accounts, waiting invoices, sums per category, running budgets, open reimbursements and missing dues. Account readers and budget owners see the budgets they work with, and what was booked against a budget only where they read every account it was booked on. An organisation can open the plan to members with the permission "View the budget plan" or show it publicly with a page block.
- **Budgets of appointments and procurements.** An appointment or an event group can spend a budget of the financial year it takes place in, chosen by those who edit appointments. Its page shows the budget with plan and use, as far as the budget plan shows them to the reader. Parts of an event group without a budget of their own spend the group's. Participation fees asked on the appointment start on the budget's account, fund and category. A reimbursement can name the appointment it was spent for, and those who sort it see where the appointment's budget is kept. A procurement can be ordered against a budget by those who own it, and the budget plan shows what is ordered and not yet paid beside what was spent.
- **Address book and payment codes.** An address book keeps names and bank details of outside parties, and members can store their own bank details. A payment code (GiroCode) for banking apps is drawn for any payee, with amount and purpose filled in. Only treasurers of a whole account change the address book and members' bank details, and the member and the other treasurers are notified of such a change. Treasurers of a single fund see the bank details of their fund's payees only, and each look is recorded. Each entry and each member has a finance page with open and settled items, reimbursements, issued documents and recent bookings, as far as the reader reaches. Treasurers and those who sort reimbursements open it from the names in the finance lists and from a Finances tab on the member's page.
- **Reimbursements.** A member requests a reimbursement with the receipt on the finance overview and follows it from requested to assigned, approved and paid. Those who set up the finances and the treasurers of a whole account sort it onto an account and fund, or onto an account a partner organisation shares and a fund of it, which receives it with the member's name and bank details. It then goes to the treasurers of that fund, or else of the whole account, who approve and pay it or send it back to sorting. A second person approves and pays it; nobody does this for their own reimbursement. The receipt is seen only by the member and those who sort or handle it. Requesting one needs the permission "Request reimbursements".
- **Membership dues.** A membership fee is set up once and opens each year on its request date with a request to pay listing the amount, payee, IBAN and purpose, and a link to the payment code. Members who join during the year owe their dues, and those who leave before the due date have them waived where nothing was paid. After the due date, one reminder goes to the members still owing, and members are notified once their dues are paid in full. A different amount applies per group or tag, the lowest where several match, and a collection covers dues asked only once. Part payments add up, dues can be waived or set by hand, and where allowed members raise their own dues, never below the least they owe, which is what counts as missing. Members see their dues with a payment code, guardians also those of the members in their care, and they pay and raise them the same way.
- **Funds on a shared account.** An account can be split into funds, each with its own holder, balance and opening share, so two associations sharing one bank account keep their money apart. Every booking, budget, membership fee, collection, invoice and statement line belongs to a fund, and several bookings move to another fund at once. People can be named to read or keep the books of one fund only, without seeing the rest of the account, and transfers move money between any funds and accounts a person keeps the books of. A single fund can be shared with a partner organisation on its own, which then sees and books that fund only, without the address book or members' bank details, and draws the payment code of the fund's invoices. Donation receipts and invoices are issued by the fund's holder. The year report can be drawn per fund.
- **Participation fees for appointments.** Someone who edits an appointment and keeps the books of an account asks a participation fee while creating or editing it, in the wizard too. Everyone accepted for the date owes it. An event group's fee is paid once by everyone accepted for the group, whichever appointments they chose. Single appointments of a group can ask a fee of their own, such as food per day. A repeating appointment asks its fee on the page of each date. A fee can be asked from a later day: until then members see it as not asked yet, and on that day they get a notification.
- **Paying and following participation fees.** Members see their fee with the payment code on the appointment, on the event group's page and on the finance overview. A withdrawal lets go of a fee not yet paid; whoever turns down a confirmed sign-up chooses whether the fee stays owed. Whoever handles the registrations sees for each sign-up whether it is paid, partly paid, open or let go, without amounts. Members of partner organisations are billed to their organisation with one collective invoice, marked as such in the invoice list. A column of the appointment's checklist can follow the fee and ticks itself once a member has paid in full.
- **Issuing invoices.** Invoices are issued on the Outgoing tab of the invoices page, each drawn from the one invoice template in use, which only people who set up the finances change. They are numbered without gaps per holder and year, such as RE-2026-0001, and marked as issued in the list. From the page of an issued invoice, its PDF can be saved and mailed until the invoice is cancelled. Treasurers of a single fund issue invoices within that fund. An invoice lists positions with quantity, unit and price; a holder liable to VAT states the VAT per rate, and a holder not liable charges none and prints its VAT note instead. A dues entry can be billed; paying the dues settles its invoice, which the member downloads from the finance overview.
- **Donation receipts.** A category marked for donation receipts confirms its income as a gift of money or as a membership fee. Receipts are drawn from the one template in use of their kind, numbered like SP-2026-0001 and listed on the Confirmations page with links to the bookings they confirm. A donation is confirmed once, and its booking can no longer be changed after that. On the finance overview, members create one collective receipt for their own donations and those of the children in their care, with their address read from the profile fields the finance settings set. Where no collective receipt template is in use, a ready one is set up with the official sentence for each kind of notice. Receipts carry the day they are issued and are refused for a donation booked after today, or once the notice is more than five years old, three years for a finding under § 60a AO.
- **Bank statement import.** CAMT.053 files and CSV exports of common banks are read per account, with a column picker for other layouts. Each line is suggested as paying an open item of the account, an invoice or dues, in full or in part, as matching an existing booking, or as a new booking, and is confirmed after review. A line carrying the short reference that starts the purpose of dues is booked as their payment on import, whoever paid and part payments included. A booking matched to a line keeps the line's amount and date, and the match of every confirmed line can be undone, which puts the line back into review. Done statements stay listed on the account, and each booked or matched line leads to its booking. Lines already imported are left out of later files.
- **Year close and auditor export.** The treasurer closes a financial year per account after counting the balance; a closed year takes no more changes, and it can be reopened with a reason by those who set up the finances. The year report comes as a PDF and as an archive with a booking list and the invoice files for cash auditors. Readers of a single fund get the report and archive of that fund. A holder's year report covers all its accounts and its funds on other holders' accounts, with the holder's sums, for whoever reads all of them; sections of a year not closed yet are marked as provisional.
- **Accounts shared with partner organisations.** An account can be shared with a partner organisation to read or to keep the books. The partner picks its own people and works on the account as on its own: bookings on the fund it chooses, invoices, dues and statements. A budget can be given to a partner organisation, which then divides it and sees only the parts on what it reads. Every change by a partner is listed on the account. An organisation can collect its members' dues and participation fees on an account or fund a partner shares, and the partner books what arrives with their reference and reports every payment and every payment taken back. Sharing is off until switched on for a partner, also within a cluster.
- **Finance notices and counts.** The treasurers of an account or fund are notified three days before an incoming invoice is due, and the day after an issued invoice was due while it is still open. Those who sort the invoice inbox are notified when invoices arrive there, with one notice while it is unread. This covers uploads, mail, invoices handed in for a procurement and uploads from a partner organisation. The sidebar counts the invoices, reimbursements and own open amounts waiting in the finances. The dashboard shows a finance panel with the reader's own dues and reimbursements and what waits for them.
- **Federation groups.** An organisation joins a federation group instead of federating with each member one by one, and joining makes it a partner of every member. Groups are found on the discovery page or reached with a group code, and they admit organisations on request or with an invite. Managing organisations accept and decline requests, remove members, appoint further managers and can hand the group over to another managing organisation, also one on another instance. Each organisation can pause a partnership made by the group, switch its features and keep single members out of its partnerships. Leaving a group ends the partnerships only the group made, and an organisation moving to another instance takes its groups along.
- **Sharing with a federation group.** Appointments, appointment templates, event groups, news, wiki entries, lending offers, quiz catalogs, test protocols and boards can be shared with a federation group as well as with single partners. Such a share reaches the group's members as they are: an organisation that joins later sees it, and one that leaves no longer does. The partner views mark what arrived through a group and can be filtered by group. In lending, a rule for a single partner comes before the rule for its group, so one piece can be held back from one member. Board access granted through several groups adds up for each person.
- **Live quiz for training evenings.** A live quiz starts from a quiz catalog with all its questions, one category or a selection, a time per question and the choice whether answering fast earns more. The projector shows a code and a QR code, and members join on their phones without signing in by picking their name. Each question appears on the projector with a countdown and is answered on the phones, multiple choice and true or false as large coloured tiles. After each question the projector shows the right answer, how many picked each answer, the explanation and the top five, while each phone shows its own points and place. The quiz ends on a podium with the full ranking, and every answer counts in the members' quiz training and in the question statistics. Running one needs the new permission "Lead live quiz", which comes with configuring tests.
- **Withdrawal deadline for sign-ups.** Appointments, event groups and templates can set until when members withdraw themselves, as a fixed moment or a span before the start. After it only the organisers withdraw a confirmed sign-up; a sign-up still waiting for a decision or on the waiting list can always be taken back. The appointment page shows the deadline.
- **Groups look after single profile fields.** A member group can be put in charge of single profile fields, such as the youth leaders keeping the Juleica date of everybody. Its members read such a field for every member it is asked of and, where allowed, change it, without seeing the rest of anybody's profile. They change it through the Edit button on the member's page, which opens only those fields; the page itself is for reading only. The groups are chosen in the field's settings under Members → Settings → Member configuration, and nobody can give a group more access than they hold themselves. A new permission, "View member list", shows who the members are with their groups and public tags, and the fields looked after by the reader's own groups. "View members" includes it, so nobody loses anything. Expiry date fields can also remind the groups that keep them.
- **Suggested changes to read-only profile fields.** A read-only profile field can let members, and guardians for the members in their care, suggest a new answer, with a note and a document the field may require. Members with "Edit members" and groups that look after the field with editing approve or deny it under Members → Changes or where they edit the member; an approved answer takes effect at once and its document is filed with the member's documents.
- **Conditions and formulas in document templates.** A check box of a PDF or of an uploaded form can tick by a condition on the member's values instead of by its text, so three boxes for female, male and diverse tick exactly one and a fourth ticks for "none of these". A condition is written with the names of the fields, and the answers of a choice are offered to pick. "If …" puts a text into any text of a template, letters included, that prints only where a condition holds, with another text or nothing otherwise. With a switch above the texts of PDF and form fields, questions, the title and the file name, a text is written as a formula instead, with field names typed directly, for example to join street, postcode and town with commas. A box or text whose condition lacks every value it checks shows that among the missing values.
- **Evaluation and results of tests.** A test's new Evaluation tab sums up every handed in attempt. Its catalog categories come weakest first, then the questions most often answered wrong, each with a bar of right, partly right and wrong answers. A click on a category shows only its questions, and a question opens into what was chosen or written. Under My results, members find every graded test with each question, their own answer and the correct solution. Guardians see the results of the members in their care in a tab per person. A result appears as soon as the grading of the attempt is finished, also while others are still writing the test.

### Improvements

- **Tests for members in one's care.** The test list shows a tab for each member in one's care, and a test opened there is written and handed in for that member. Which tests are open follows that member's own permissions, also for accounts that only look after others.
- **Open payments on the tasks page.** The tasks page lists every open fee or dues entry that is already asked, for the member and those they look after, with amount, due date and payment code. Payee, IBAN and purpose show on lines of their own with a copy button, here and under My finances. A member marks a payment as done, which takes it off the page and shows the treasurer the report until the payment is booked.
- **Finances in the quick search and the statistics.** The quick search finds invoices by their number, invoices and dues by their payment reference, bookings by their number such as 2026-0007 and donation receipts by their number. It finds only what lies on the accounts and funds the reader reads. The instance statistics count shared accounts and funds among the shared content.
- **Members leaving with open finances.** Before a member is marked former, the dialog lists what is still open in the finances: open items, running reimbursements and accounts or funds they are the only treasurer of. None of this stops them from leaving, and amounts show only to those who read the finances concerned. Afterwards the treasurers concerned are notified, or those who set up the finances where nobody else keeps the books. Running reimbursements can still be paid out, and approval, payout and rejection reach the former member by plain mail until the reimbursement is done. Their bank details are removed once nothing is open any more.
- **Prices, invoices and reimbursements for procurements.** A procurement can carry a price. Where the organisation keeps its finances, an incoming invoice that is open or paid can be linked to it or uploaded into the invoice inbox, and gear a member bought can be linked to their paid reimbursement instead. One invoice or reimbursement can cover several procurements, and its amount is split evenly as their prices, keeping a price set by hand. People who cannot see the invoice or reimbursement in the finances see only whether it is submitted, open, paid or cancelled, never the receipt. The procurement page sums the costs per inventory of what is ordered and of what was delivered in the current financial year, and the page of an invoice shows its procurements.
- **Quiz catalogs and test protocols for chosen partners.** A quiz catalog or a test protocol is shared with every partner, with chosen partners or with federation groups, instead of being only switched on or off.
- **Waiting lists give a tag on joining.** Next to the join group, a waiting list can name a tag that everybody it takes in receives. A tag that takes its members from a rule cannot be chosen.
- **Score formulas of waiting lists.** Formulas can combine conditions with and, or and not. While a formula is typed, the input offers the fields, the functions and the answers of a choice field, and marks a mistake where it starts. Texts compare whatever their case, a number written with a comma counts as a number and a date written as day.month.year as a date, which can move entries on lists that rely on such values. A field written in quotes in a stored formula loses its quotes with the update and keeps working.
- **Placeholders and questions in document templates.** Placeholders show as labelled chips in every text of a template, including titles, file names, PDF fields and form fields. Two functions combine placeholders: one prints the first value that is present, the other joins all present values with a separator. The member, both guardians, the issuer and whoever creates a document share one set of placeholders: names, birth date, age, member since, member type, email address, gender, pronouns and a salutation such as "Mr" or "Ms". An empty value takes the blank after it along, so a missing salutation leaves no gap before the name. Questions no text uses any more can be removed in one step. Placeholders that share a name show where they come from, and every full name reads "First and last name".
- **Make-up writers and tests without the practical part.** A member let into a test by hand can write it until that access ends, also after the test's end, as long as the test is not closed. One action lets in everybody the test is meant for who has not written it yet, or moves their deadline further out. After the end, the test link lists only these make-up writers. Those who manage tests can waive the practical part for single members, when letting them in or later from the attempt's menu, and require it again there. Such an attempt is judged on the theory alone against the test's pass mark, and the attempt list marks it "without practical part".


### Changes

- **Station becomes organisation.** The interface, the help center, mails and notifications use the word organisation instead of station, since Ember is also used by support associations and other bodies. The organisation pages moved from `/station` to `/org`, the public pages from `/public/station` to `/public/org`, and the help center from `/helpcenter/station` to `/helpcenter/org`. Old addresses in calendars, mails, bookmarks and printed sheets keep working and lead to the new ones. The inventory menu groups movements, lost, damaged and procurement under Handling.
- **Finances start switched off.** Every organisation starts with the finance module switched off and switches it on under the modules when it wants it. The first time an organisation switches it on, its Team member type may request reimbursements. The organisation can take that permission away again, and switching finance off and on does not bring it back. A checklist on the finance setup shows those who set up the finances what is still missing: a holder with address and exemption notice, an account, a treasurer on every account and someone who may request reimbursements. Until everything is done, the same checklist appears on the finance overview and on the dashboard. The modules page links to the finance setup while finance is on.
- **Row actions in a menu.** Rows that offered more than three icon buttons keep their main action as a button and gather the rest in a menu with labelled entries. This applies to the public pages, protocol sections, the waiting list, discovery peers, the problem log and calendar feeds.
- **Reopening test attempts is kept to those who manage tests.** Only those with the permission to manage tests can open a handed in test attempt again. Those who only grade tests can no longer do so. A graded attempt shows the solutions, and after reopening they could be used.

## v26.28.8

The web interface runs on a Node.js release with the latest security fixes.

### Security

- **Web interface on a patched Node.js.** The image of the web interface is built on Node.js 26.15.1. It closes the vulnerabilities fixed in the Node.js security release of December 2026.

## v26.28.7

Signing in on a new device asks for consent once.

### Fixes

- **Consent asked twice when signing in.** Signing in on a new device asked for consent on the sign-in page and once more right after. An account that had agreed to older texts was also asked again although the current ones were agreed to in the same browser before signing in. That agreement now counts, and the question is asked only once.

## v26.28.6

Long appointment names on the dashboard no longer push their badges out of view.

### Fixes

- **Badges cut off under My registrations.** On the dashboard, a long appointment name pushed the category and the status of a registration out of its row, so they were cut off or missing. The name now takes up to two lines and is shortened after that, and both badges stay visible.

## v26.28.5

A handed in test attempt can be opened again or deleted from the test's results. While a test is written, answered questions are marked green.

### New Features

- **Keep a question for later.** While writing a test, "Keep and next" sets a question aside, and its number turns yellow. Past the last question, the next button goes through the kept questions in turn until they are cleared.
- **Open a test attempt again or delete it.** Each attempt in a test's results has a menu for reviewers. An attempt opened again keeps its answers, so the person changes them and hands it in anew. Its time limit starts over and all grading is dropped. A deleted attempt loses all its answers, and the test starts from the beginning.

### Improvements

- **Continue a test by link on another device.** A name that already takes a test by link on one device can be picked on another one. After a confirmation, the test goes on there with its answers so far, and it ends on the first device.
- **Writing a test.** The numbers of the questions stay in one row, which scrolls along and keeps the current question in the middle. Answered questions are marked green there. The button to hand in appears once every question was opened, and until then the number of questions not yet opened is shown.

### Fixes

- **Shuffled questions in the same order for everyone.** A test set to shuffle its questions mixed them once when it was activated, so every participant saw the same order. Every attempt now gets an order of its own, in the app, by link and on every printed sheet. The sections keep their order, and only the questions within a section change places.
- **Handing in a test took long and could fail.** Handing in a test wrote every answer again, one after the other, so the page reacted only after a long pause. Pressing the button again in that time showed an error, although the test had been handed in. Only answers changed since the last save are written now, all at once. The button shows that the test is being handed in and cannot be pressed twice.
- **Several answers in multiple choice tests.** In a test, a multiple choice question with only one correct option let only one option be ticked, unlike in training. Every option is now ticked on its own, so the question no longer gives away how many options are right.
- **Points per correct answer for selected questions.** Setting the points per correct answer for several selected questions of a catalog changed only multiple choice questions. It now applies to every question type scored by parts.

## v26.28.4

A test's practical part is chosen as a protocol, and the test starts its own run.

### Improvements

- **Practical part from a protocol.** A test with a practical part now picks a protocol instead of an existing run, and the test starts a run of its own, named after the test and dated on the day it starts. While the run is open, it follows a new title or start of the test.
- **Test sections without a title.** A section of a quiz test can do without a title. It then shows only its number instead of "Untitled section".

### Fixes

- **Who reported a question.** Open notes on a catalog's questions showed "Unknown" as their author, even when a member had written them. They now show the member's name.

## v26.28.3

Test runs choose their examinees by role, group and tag with an And/Or switch, and an open run takes in further members or lets go of some. The caregiver key of the attendance billing bills a set number of caregivers for the first group of children.

### Improvements

- **Start and end fields work alike everywhere.** Appointments, event groups, attendance sheets, forms and quiz tests ask for a start and an end in the same way. An empty end takes the start, a changed start moves the end along, and an end before the start is pointed out.
- **Caregiver key with a first group.** The billed attendance report sets how many caregivers the first group of children bills, and every further started group bills one more. The defaults are ten children per caregiver and two caregivers for the first group: two up to ten children, three from eleven and four from twenty-one. Saved filters keep billing as before. An attendance sheet can bill every caregiver present with all their hours, whatever the number of children, for example at a training for caregivers only.
- **Examinees of a test run.** Role, group and tag choices for a test run combine with an And/Or switch, as in other audience pickers. Before, they always combined with Or, without any indication. Members picked one by one are always included. While a run is open, further members are added the same way, and a member is removed from it. Removing a member deletes the results recorded for them, and the confirmation points this out.

### Fixes

- **Prefills of event groups offered linked fields.** The prefills of an event group's attendance sheet also listed fields that one of the event group's own fields already fills in. These fields are no longer offered there, as in the appointment form.
- **Cut-off dates in event group appointments.** The start and end of an event group's appointments were drawn so narrow that the day and the time were cut off. They now take half a row each, and an empty end takes the start, as in the appointment form.
- **Join date of members from the waiting list.** A member taken in from a waiting list kept the day their trial began as their join date, so the trial counted as membership. Joining now sets the join date to the day of joining.
- **Large numbers moved with an organisation.** In some cases an organisation moved to another server lost large numbers on the way, such as file sizes above 2 GB. They now arrive unchanged.
- **Hints in dialogs.** The explanation behind an info icon was cut off inside dialogs and showed twice on a desktop browser. It now opens above the icon in full, once.
- **New appointments read as restricted.** In some cases a newly created appointment was treated as meant for only part of the organisation, so it could not be shared with partners right away. A new appointment is now read as open to everybody unless an audience is set.
- **Catalog picker in test sections.** In some cases the catalog of a question source in a test section shrank to an empty arrow, so the chosen catalog could not be seen or changed. The picker now keeps its width and the row wraps instead.

## v26.28.2

Quiz catalogs can be opened to the quiz block of the public website. Monitoring pages show correct API response times and name every kind of stored file.

### Fixes

- **API status figures skewed by open message tabs.** On the API status page under monitoring, the average response times included the connection that keeps a messages tab up to date, which stays open for as long as the tab does. That connection is no longer counted, and its past entries are removed.
- **Quiz catalogs for the public website.** A quiz catalog could not be opened to the quiz block of a public page, since no setting for it existed. The catalog page has the switch "Usable on the public website".
- **Unnamed storage categories.** The storage pages under monitoring showed some categories by their internal code, such as the pictures of inventories, signatures and document template previews. Every category is shown by its name.

## v26.28.1

The attendance report can be billed with a caregiver key.

### Improvements

- **Quarterly attendance report by month.** The printout of a quarter shows the whole quarter as a summary on its first page. Each month follows on a page of its own with its summary and sessions.

- **Attendance report with a caregiver key.** The attendance report can be billed with a caregiver key: the chosen members count as caregivers, and children, by default members, are counted per session. One caregiver per started group of children is billable, eight by default and adjustable. Where more caregivers were present, each one's hours count by their share. The shares are added up per caregiver and rounded up to full hours once, while each session shows its share cut to two decimals. The children present can be listed by name as participants, and the preview, the printout and the spreadsheet show the billable hours. A saved filter keeps the caregiver key.

## v26.28.0

Inventories, their kinds and their pieces carry documents from the media library, such as the manual of a pump or the test certificate of a ladder. Headers and footers of letters are kept once, in named variants, and every letter template that prints one takes a change from its next document on. Inventories, attendance templates, appointments, event groups, forms and polls can be created step by step with a wizard that shows what each answer leads to. Quiz training remembers every question and asks first for what is due.

### New Features

- **Documents on inventories, kinds and pieces.** Files from the media library hang on an inventory, a kind or a single piece, each with a label, an order and an "Internal" switch. A piece's page lists its own documents, then those of its kind and its inventory, and the kinds of an inventory show how many documents they have. Internal documents are seen only by those who edit the inventory. A member sees the documents of a piece handed to them under My inventory, except internal ones. Documents of a kind or a piece switched to "Show in lending" appear for lending partners on the lending product page.
- **Shared headers and footers for letters.** A new page Documents → Templates → Headers and footers keeps named variants of both, for a station and for an association. A letter template prints one of these variants in place of its own header or footer, picked in a dialog that shows each variant as it prints, and the templates of an association's stations may print the association's. A changed variant reaches every template that prints it from its next document on, and a confirmation before saving shows how many templates that is. One variant per part can be the standard that new templates start with.
- **Event categories have managers.** Each event category can be given managers: member groups, member types, tags or single members. They create, change, cancel and delete the appointments and event groups of that category and handle their sign-ups, without the station-wide rights for appointments. They move appointments only between categories they manage, while sharing with partner stations, templates and the categories themselves stay with the station-wide rights. Waiting sign-ups, passed deadlines and new comments on these appointments also reach the managers of the category, and the sidebar counts the waiting sign-ups of their categories. The page for managing appointments lists only the appointments and event groups of their categories.
- **Creating things step by step.** Inventories, attendance templates, appointments, event groups, forms and polls can be created with a wizard, offered next to the usual create button. On the appointments page, a single create button asks what to create and then whether by form or by wizard. It asks one thing at a time and shows what follows from each answer. Everything is created at the end, and the usual editor then opens with a note that everything can be changed there. An event group is created together with its appointments, each in its block. An unfinished wizard is kept in the browser for two weeks and offered again. The first steps of a new station and the setup assistant open the appointment wizard.
- **Quiz training with a memory.** Training grades every answer when the solution is shown and keeps each question in one of five boxes: a right answer moves it up, a wrong one back to the first box. A question comes back after three, seven, fourteen or thirty days, depending on its box. Training asks for the due questions first, or only the weak ones, or all of them, and free answers are judged by the learner with "Known" or "Not known". Each catalog shows a bar of its boxes, and the end of a session shows how the answers went. Training can be limited to some categories and to a range of difficulty. The progress is seen only by the member.
- **Points, streaks and skipping in quiz training.** A right answer earns points, with a bonus for every right answer in a row, and brings Ember out cheering. A flame above the question counts the current streak, and three, five and every tenth right answer in a row get a bigger celebration. Revealed connect questions draw their right lines one after another. The end of a session counts up its points and shows the longest streak. A question can be skipped without being graded, and going back shows the previous question as it was left. Animations stay brief and are left out where the device asks for reduced motion.
- **Explanations for quiz questions.** A question can explain why its answer is right. The explanation appears only once the question is answered: in training, in the quiz teaser and in the test review. The AI drafts explanations for one question or for a selection, and nothing is saved before a person takes it.
- **Statistics per quiz question.** An opened question shows how often it was answered in tests, what share of its points was reached, how often each option was chosen and which wrong entries come up most, beside its training results. A small bar on each question shows the share reached once five answers are graded, so the difficulty estimate can be compared with real results. A wrong option nobody picks and a question nearly everybody gets right are marked. Only answers to the current wording count, so changing the text, the answers or the picture starts the statistics again.
- **AI proposals for free test answers, typed gaps and enumerations.** In the review of a test, the AI proposes points and one sentence of reasoning for every open free answer, started with "Grade with AI" for one attempt or for the whole test. A proposal counts only once a person takes it into the points, and it is marked as taken. An answer the AI finds right but missing from the sample answers can be added to them, after correcting its spelling. The AI receives the answer text only, never the member's name, and members never see the proposals. Gaps typed in without a word list and enumerations that are not fully right get a proposal as well, judged gap by gap and field by field, and taking it sets those marks.

### Improvements

- **Preview while editing files.** Where files are attached to an appointment, a template or an inventory, a click on a file opens its preview, and every file shows a thumbnail.
- **Letters on paper.** The template editor shows the header, the text and the footer on one white sheet with the page's margins, in the light and the dark theme alike.
- **Page settings for letters.** The space between the text and the header and footer can be set per template, and a shared header or footer can bring its own space to the paper's edge and to the text. A new page, Page and fonts, sets the margins, spacing, text size and fonts new letter templates start with, for a station and for an association. Templates already written keep their own.
- **Placeholders in what signers confirm.** The statement a signer confirms at a signature line or a PDF signature field takes placeholders, such as the member's name or the appointment. They are filled in when the document is generated, and its signers confirm exactly these words.
- **Copying an attendance template takes everything.** A copy now also takes the member types and the preparation and follow-up rules of the template. A rule whose group or tag no longer exists is left out.
- **Difficulty and rewriting of quiz questions.** A catalog has a range of difficulty from 1 to 10, which the AI writes its questions and wrong answers for, and the wrong answers it writes are harder to tell from the right one. Generated questions are spread evenly over that range and keep the level they were written for, and a single generation entry can narrow it. Each question can carry its own difficulty, set by hand or rated by the AI, shown as a badge, used as a filter and summed up as a spread in the catalog. The AI writes a single question again, a selection or every reported question, at its own level or a chosen one; changed words are marked, and nothing is saved before a person reviews it. Saving a question written again from a report closes the report. The AI also checks questions for flaws and files each finding as a note on the question.
- **Shown solutions mark the answer given.** When the solution is shown in training and in the quiz teaser, the given answer stays in place with right parts green and wrong ones red, and the test review marks answers the same way. Missed right answers, the right word of a wrong gap and the right place of a misplaced item are shown beside it.
- **Tests draw questions by difficulty.** Each question source of a test can be limited to a range of difficulty, and the test builder shows how many questions match.
- **Moving and copying quiz questions.** Selected questions move or copy into another catalog of the organisation. Moved questions keep their tests, answers, reports and statistics. A question a running test draws from stays where it is, and the dialog shows which test draws from it. Copies take the pictures along.
- **Categories of a quiz catalog.** A catalog lists only the categories its questions carry, each with the number of its questions. When editing a question, the category choice shows these first with the same number, and all other categories of the organisation below them.
- **AI settings open where they are needed.** An AI action started without a key opens the AI settings in a dialog. Once a key is saved there, the action carries on.
- **Generating wrong answers for a whole catalog.** The page that generates wrong answers for all multiple-choice questions of a catalog also adds distractors to matching questions. Besides adding a number or filling up to a number of answers in all, it can fill up to a number of wrong answers. The same choice is offered when generating wrong answers for one question.
- **Marking answers in the test review.** In the review of a test, each field of an enumeration shows whether it counts as right and changes with a click, and the points follow at once, as gaps of a gap text already do. For a free answer, the check or the cross is outlined while the answer counts as right or wrong. A gap or field counted right that the solution does not hold yet can be taken into it with a plus, as a further variant of the gap or an accepted answer of the enumeration.
- **Several right words in one gap.** A gap of a gap text can accept several words, written in its brackets with a bar between them, such as fires or blazes. The first word is shown as the solution, and each counts as right in tests, training and their statistics. Generated gap texts may come with such variants.
- **Shaping generated questions.** Question generation offers every text question type, enumerations included. Each entry sets how its questions are built, as ranges such as the right and wrong answers of a multiple-choice question or the sentences and gaps of a gap text. The browser keeps these numbers per type. An entry can take several categories, and its count then applies to each of them. Questions that miss the chosen numbers are dropped, and the review shows how many of the questions asked for are missing. Writing questions again with AI keeps their size by default and offers the same numbers, per question type when several are written at once.

### Changes

- **Editing appointments includes their sign-ups.** Whoever may create and edit appointments also confirms and declines their sign-ups, without the separate right for sign-ups.
- **Kinds open in place.** On the edit page of an inventory, a click on a kind opens it in the list with its name, icon, photo, fields and documents, instead of a window. Deleting a kind sits in the actions menu next to it.
- **Enumerations with one field per answer.** An enumeration shows one numbered field for each answer it expects, and every enumeration states that number. An answer counts when a field holds it, also within a longer text, in any case and with a small typo. Several answers in one field count as well. Where the order matters, the answers count in any order, and naming all of them in their order adds one point, which the question editor can change. The test review shows that point as a mark of its own.
- **Points from the parts of a question.** Multiple choice, fill-in-the-blank, matching, ordering, enumeration and picture questions always take their points from their parts and the points per correct answer. Their total can no longer be set by hand. Questions that had a total set by hand keep it, and their points per correct answer are adjusted to match. Free text, picture with text and true or false questions keep their own points.
- **A tidier documents menu.** In the documents menu, the store and the generated documents sit together under Store, and templates, headers and footers and fonts under Templates. The entry for creating documents oneself shows only where a template is offered for the reader or a member in their care.

### Fixes

- **Missing buttons to edit appointments.** Members allowed to create appointments, but without full access to appointments, saw no buttons to edit, cancel or delete an appointment and none to create one. The buttons now follow the permission to create appointments.
- **No count of waiting sign-ups for those who handle them.** Members who handle sign-ups without full access to appointments saw no count of waiting sign-ups in the sidebar. The count now shows for them.
- **Connect questions broke on phones.** Long terms of a connect question ran off the screen, and the line to the term connected last could end inside its tile. Terms now wrap, and every line ends at the border of its tile.
- **Terms on a labelled picture covered each other.** When numbers sat close together, a term put on one covered the next number and its term. Terms now sit under their number, no wider than the space beside it, and step aside while another term is being placed.
- **Fully right answers counted only half.** Matching and ordering questions written before half points per correct part were introduced earned only half of their points, even with every part right. In training such an answer showed as partly right. These questions now keep their points per part, and an answer with every part right always earns all points.
- **Questions changed by AI kept their checked mark.** Wrong answers, matching distractors and explanations an AI wrote into a question left it as a person's question or as a checked AI question. Such a question is now saved as an unchecked AI question and has to be checked again. The same holds for imported questions that received wrong answers from an AI.
- **Picture solution missing in the test review.** When a test was reviewed, a "picture and text" question showed the answer given but not the solution written with the question. The solution now shows below the answer.
- **Enumerations graded wrongly.** Enumerations written in the question editor earned no points in tests, even when fully right. The lines written for an enumeration in a test were not kept, so the review showed no answer. An enumeration that expects three items but accepts ten earned points for all ten, more than could be reached. Enumerations are now kept line by line and graded by the items they expect, and further accepted answers count as right alternatives. The question editor sets the number of expected items and whether their order counts.

## v26.27.5

Several pictures can be added to an image matching question at once.

### Improvements

- **Several pictures at once for image matching.** The editor of an image matching question adds several pictures in one go, one pair per picture. Each pair takes its term from the file name, ready to be corrected.

### Fixes

- **Black pictures after uploading.** Pictures with a transparent background, such as pictograms, arrived black after uploading, most visibly in image matching questions. Transparent areas are now white.

## v26.27.4

Fill-in-the-blank questions take their words right in the gaps of the text.

### Improvements

- **Choosing words right in the gaps.** Fill-in-the-blank questions in training, tests and the quiz teaser show their fields directly in the gaps of the text. A gap opens a slim list of the words, and words already placed are struck through there and in the word list above the text. A small cross after a filled gap empties it again.

### Changes

- **Word choice follows the wrong words.** A fill-in-the-blank question offers its words to choose from exactly when wrong words are given, also in tests and on the paper sheet. The separate dropdown switch in the question editor is gone.

### Fixes

- **Answers visible in fill-in-the-blank training.** Training and the quiz teaser on pages showed the text of a fill-in-the-blank question with its answers in square brackets. The gaps are now blank, as they are in a test.

## v26.27.3

Quiz tests can be taken by link and QR code on one's own phone, without a login. Matching questions can carry entries that match nothing.

### New Features

- **Quiz tests by link and QR code.** A test's menu opens a page with its link and a large QR code, and the people the test is meant for pick their name on it and take the test on their own phone without a login. A phone can be freed for another one, and the answers given so far stay.
- **Leaving the test page is counted.** Every test written on screen counts how often its page went to the background, by another app or tab. The list of attempts and the evaluation show the count from one on.

### Improvements

- **Question sources of quiz tests.** A source of a test section can draw from several categories of its catalog at once, spread evenly over them. The category list only offers categories that hold questions in the chosen catalog. The number of questions is capped at what the catalog and categories hold, and saving refuses a source that asks for more.
- **Entries that match nothing in matching questions.** A matching question can carry extra entries on the left or the right that pair with nothing, so that side is longer than the other. Joining one of them earns no point. The editor offers them under "Matches nothing" together with a side switch, and the AI can suggest them. Questions written or converted by AI may come with such entries, and the wrong-answer column of an import adds them on the right. Printed sheets show them on their side.

### Changes

- **Default points per correct answer.** New enumeration, matching and ordering questions start at half a point per correct answer, also when created by AI or imported. Multiple choice, fill-in-the-blank, free text, true or false and picture questions stay at one point, and imported multiple choice questions now get one point instead of half a point. Existing questions keep their points.

### Fixes

- **Board access with "and" or "or".** The access settings of a board showed a switch between "and" and "or" that had no effect, since a board always lets in members who match any of the picked types, groups or tags. The switch is gone.
- **Matching questions entered from paper.** When a paper sheet was entered, its matching questions could score no points even with every pair right. The pairs entered are now graded.
- **Start and end of new quiz tests.** A start and end time entered while creating a quiz test were not saved, so the test showed no time window afterwards. Both are now kept from the start.
- **Combining test restrictions with "or".** When a quiz test was created or edited, switching its restrictions to "or" had no effect, and they stayed combined with "and". The choice is now saved and shown again.
- **Order of quiz questions.** After a question was saved, it could jump to another place in the catalog list, and questions sharing a place showed in changing order. The list is now sorted by category and then by the order the questions were created in.

## v26.27.2

Quiz questions written by an AI are marked, and the mark shows whether somebody has checked them. An AI can turn a quiz question into another question type. The question list of a quiz catalog shows the answers of every question, wrong ones included. Enumeration questions show their question type and points when opened in the editor.

### New Features

- **Converting quiz questions with AI.** A question in the catalog list can be turned into another question type by AI, for example a free-text question into a multiple choice question, and opens in the editor to be checked before it is saved. Several selected questions can be converted at once, while questions already part of a test, an attempt or a printed sheet keep their type.
- **Origin of quiz questions.** Every quiz question records whether a person or an AI wrote it. Questions taken over from AI generation, rewritten by it or given wrong answers by it carry the mark "AI, unchecked" in the question list. A switch "Checked" in the question marks them as checked, and several selected questions can be marked at once. A filter above the list shows the questions of one origin. Existing questions count as written by a person.

### Improvements

- **Question list of a quiz catalog.** Every question in the list shows its answers right away, with the wrong options and words marked, so it no longer has to be opened to be read. A switch "Show answers" above the list hides them again and is remembered in the browser. An opened question closes by a click on its header. Closing a question with changes not yet saved asks before they are discarded.

### Fixes

- **Enumeration questions in the editor.** When an enumeration question was opened for editing, the question type field stayed empty and the points showed 1 regardless of the answers. Both now show the right value.

## v26.27.1

Several pieces of an inventory get a place, a field value or their ids taken away in one step. Ids of pieces are unique within an inventory, and optionally across the whole instance. The fields of a kind show on the piece, and chosen ones reach partner stations in lending. A piece remembers the box it lay in and goes back there on return.

### New Features

- **Unique ids for pieces.** No two pieces of an inventory may carry the same id, compared without case and surrounding spaces. Each inventory can switch this off in its settings. Instance administrators can require it across all stations under Settings, where the number of ids already taken twice is shown first. Ids taken twice before stay, are marked "duplicate" in the item list, and a refused id is shown right at the id field.
- **Field values of a kind, on the piece and in lending.** Choosing a kind while editing or creating a piece shows that kind's fields at once, and values typed under a field of the same name stay. A piece's page lists its field values, and the item list can show the fields of each kind as columns. Every field has a switch "Show in lending". Partner stations then see its values under the kind or the single piece. Where the pieces of a kind differ in such a value, they are listed one by one, and a partner can ask for exactly one of them.
- **Pieces remember their box.** A piece handed to a member remembers the box it lay in. Taking it back offers "Back into <box>", ticked by default, and the piece's page shows the box while it has no place. Unticking it forgets the box.

### Improvements

- **Changing many pieces at once.** The selection bar of the item list can now set the place of all selected pieces, set one field value that all of them have, and remove their ids after a confirmation. A message shows how many pieces were changed and how many were left as they were, for example because they are out on loan. A filter narrows the list to pieces with a duplicate id.
- **One item list on both inventory pages.** The edit page of an inventory shows the same item list as its detail page, with kinds, places, loan marks and the selection bar. The place of a piece in the list opens its box in the storage.
- **Storage shows the pieces' icons.** The pieces in a box are drawn with the icon of their kind, or otherwise of their inventory.

### Changes

- **Storage moves up in the sidebar.** The storage entry now sits directly below the inventories.

### Security

- **Member checks stay within the station.** During a member check, gear could be handed out or taken back for members and pieces of another station when their number was known. Every step of a member or container check now has to name a member, piece or container of the checking station.

## v26.27.0

People who already have an account on this instance can be invited into a station by their name. Gear of partner stations is found in a catalog with photos, descriptions and a calendar per product. A request list collects it and sends one request per station. Quiz tests can be printed on paper, and the answers on a returned sheet are entered and graded afterwards.

### New Features

- **Invite people of this instance by name.** The member wizard finds people who already have an account on this instance by their name and asks them to link it, without anybody knowing their address. People who share a station or an association with the inviting manager can be found, everybody else only after turning on "Findable from every station" under Account → Links.
- **Photos of inventories and kinds.** An inventory can carry a photo, and a kind can carry one of its own that its pieces show instead. A single piece can carry a photo of its own as well. The photo appears on the stock page, on a piece's own page and in the overview of what the station lends. Partner stations see the photo, or otherwise the icon, in the lending catalog. With a partner on another server this works once both run this version, and lending between the two pauses until then.
- **Calendar feeds for the station.** A station can create calendar subscriptions for shared calendars such as a screen in the station, each showing appointments up to a chosen visibility (public, all members or everything) and leaving out chosen categories. Event managers manage them under Events → Calendar feeds, and the permission can also be given on its own.
- **Lending catalog and request list.** Partner gear appears in a catalog, one tile per inventory, searchable by names and descriptions of inventories, kinds and single pieces. Chosen days, the search and the filters stay in the address. A product page shows the description, the kinds with their free counts, single pieces such as one particular game, the address of the station, and a calendar of what is free on which day. Gear goes into a request list shared by the station, which checks again what is still free and sends one request per partner station. The note goes along as the first message, and an answered request can be put back into the list with "Borrow again".
- **Sets of gear for lending.** Gear of one inventory that is usually lent together can be bundled into a set, such as a tent with four benches. A set has its own name, description and photo and is made on the inventory page or on the offer page. A partner station sees a set only where it is offered all of its parts. It appears as its own tile in the catalog, with its own row in the calendar of the product page. Partner stations borrow it as a whole through the request list or on the gear page of an appointment. The request lists the parts, and its first message holds the name of the set.
- **Descriptions for lending.** Inventories, kinds and single pieces carry a description in Markdown that partner stations read in the catalog.
- **Offer page for lenders.** Lending → Offer shows the station's inventories as partners see them, with who each inventory, kind and piece is offered to, editable in place, also for several rows at once. Texts and photos are edited beside the list, and "View as" greys out what one partner station is not offered.
- **Lending calendar.** Lending → Calendar shows every product as a row over four weeks, with requests as bars, block periods hatched and days marked where more is asked for than there is. Dragging over the days of a product, of one of its kinds or over the dates blocks them for it or for the whole station. A block holds back all of it, a number of pieces, or chosen pieces such as three games for the station's own camp.
- **Return check and reminders.** Gear that comes back is checked piece by piece as in order, damaged or missing. Missing pieces are marked lost, and the result goes to the borrowing station as a message. The borrowing station of overdue gear can be reminded with one click. A reminder also goes out on its own once, the day after the last day.
- **Damaged gear.** A piece can be marked damaged on its own page, during a member or container check, or when it comes back from a loan. Its page, the member check and the return take a note on the damage. A damaged piece is not handed out, not lent and not counted as free until it is marked repaired. A piece a member holds from an inventory of copies gets a swap in the same size, where the station uses movements. Inventory → Organisation → Damaged lists every damaged piece with its note, and a piece beyond repair is given up the way a lost one is.
- **Notifications and replacements for lost and damaged gear.** Members who look after the inventory get a notification when a piece is marked damaged or lost, with a link to the list where they can act on it. On the lists of lost and damaged gear, "Reorder" opens a procurement for a replacement, already filled in with the inventory, size, member and a note. The row then shows whether the replacement is planned or ordered and links to it, or to the movement already bringing one. Once the replacement arrives, the old piece is booked as replaced: it leaves the inventory and every count and stays in a loss book. A member's page lists what they lost and got replaced.
- **Picture questions in quizzes.** Two new question types work with pictures. "Label a picture" places terms on a question's picture, either on numbered markers or in zones that are not shown. "Match pictures" pairs each of several pictures with its term. Both can offer wrong terms as distractors. Terms are placed by tapping, by dragging or with the keyboard, and both types are graded automatically. Printed sheets show numbered markers or lettered pictures, and grading and training show for each term where it belongs.
- **Quiz tests on paper.** A running test can be printed as paper sheets, either a number of blank ones or one with a name for each person chosen. Every sheet has a code and a QR code and shuffles its answers in its own order. Scanning the code opens a page where the answers on the sheet are entered in the order they were printed, and the result is graded like a test taken on screen. The test page lists every printed sheet with its status, and a sheet nobody returned can be voided. Attempts entered from paper carry a "Paper" mark.
- **Practical part for quiz tests.** A test can name a run of a test protocol as its practical part, with an optional pass mark over theory and practice together. Handing in the test, on screen or on paper, puts the person on that run. Afterwards the person sees which stations to go to and who examines them, and printed sheets show the same under their title. The attempt list and the grading page show theory, practice and the total with passed or failed. A protocol section below its own threshold fails the test however high the total is. A result recorded in the run before the test can be counted in with one click.

### Improvements

- **Kinds and tags on the inventory pages.** On the stock page, several pieces can be selected and given a kind, or have tags added or removed, in one step. The search of an inventory finds pieces by their kind and their tags, also while those columns are hidden. Free pieces offered for handing out show their kind. A piece's own page shows its tags, and editing the piece changes them.
- **Icons of inventories and kinds.** The icon of an inventory, a kind or a container type is changed by picking another one, without removing the old one first. The list shows every icon instead of only the first ones. New icons cover furniture, trailers, grills, a bouncy castle and other things for festivals and events. Pieces show their kind's icon where the kind has one.
- **Appointment maps open on request, with navigation.** A pinned place on an appointment's page shows a map button behind its address, and the map opens only when the button is pressed. Below the map, links start navigation there. Android phones offer their own choice of navigation apps. iPhones and computers get Apple Maps and Google Maps, and the OpenStreetMap link stays.
- **Any place field as the location in the calendar.** A place field of an appointment, a template or an event group can be marked as the location in the calendar. Only one place field per form carries the mark, and an appointment's own mark wins over the one of its event group.
- **Meeting point in appointment documents.** Documents for appointments have a new placeholder for the meeting point. The location placeholder keeps showing where the appointment takes place, so photo permissions and similar forms stay as they are.
- **First steps come three at a time.** The dashboard shows at most three first steps at once, with the station's setup before a person's own. A step that builds on another, such as inviting members after setting up mail, appears once that one is done or skipped.
- **Procurements are planned, ordered and summed up.** The procurement page lists open procurements first. A new procurement is planned until it is marked ordered, and the page shows when and by whom it was ordered. Above the list, a summary shows how much is still to be procured per inventory and size, and clicking a line narrows the list to it. Fulfilled procurements sit below in a folded section, most recent first. Internal and external inventories settle by their type whether a procurement brings the station's piece or the association's, a mixed inventory records it per procurement. Gear a member is still missing can be procured right from their page, and both that page and the overview of members and their gear show the open procurement.
- **Member and container checks switch apart.** Inventory checks have two parts of their own on the module page: checking a member's gear and checking a container. A station can keep one and switch the other off. Self-checks are now a part of member checks, since a reviewed self-check is recorded as a member check. Switching off inventory checks or member checks also switches off self-checks.
- **Personal calendar subscription by category.** The personal calendar subscription can leave out chosen categories under Profile → Settings. Appointments the member or someone in their care is signed up for stay in it.
- **Permission picker shows what includes what.** An opened area of the permission picker shows its permissions as a tree, each one indented below the permission that includes it. A permission included by several others appears once, with a line naming the others.
- **Stations side by side in several tabs.** Each browser tab keeps the station and the association it shows, so two stations can be open next to each other. The address of a station page includes its station, so a copied link or a link opened in a new tab opens the same station.
- **Quiz catalogs keep their pictures.** A catalog is exported as a ZIP file with all its pictures, and importing it brings them along. Copying a catalog to another station and the public view of a catalog include the pictures as well.
- **One answer order per quiz attempt.** The answers of a test are shuffled once for each attempt and keep that order after reloading the page. The grading page shows them in the order the person saw. An attempt entered from paper keeps the order of its printed sheet.

### Security

- **Lending requests and assignments are checked against what is offered.** A partner station could ask for gear the lending station had not shared with it or had held back. Every line of a request now has to name gear that is offered to the asking station. Gear could also be set aside for a request line outside the request being worked on. Each assignment now has to belong to that request. A request also only moves along its steps, so a loan with gear still out can no longer be closed or called off before the gear is checked back.

### Changes

- **Lending section reorganised.** The lending section opens on an overview of what the station lends and what it borrows, each sorted by the next step, with every request in one table below. Requests are answered there directly. The catalog, the request list, the offer page and the calendar have their own entries. The borrowed gear page and the single request form are gone, and their old addresses lead to the overview and the catalog. Only the lending station marks gear as returned, through the return check. The asking station can withdraw its request until the gear is handed over.
- **"Found again" replaces "Replaced" for lost pieces.** The action that brings a lost piece back is now labelled "Found again". "Replaced" now books a lost piece out of the inventory and into the loss book, on the list of lost gear and on the piece's own page.
- **Inventory sidebar tidied up.** Movements, lost, damaged and procurement sit together under "Organisation" in the inventory section, and "Inventories" moves up right below the overview. Lost gear has its own page there instead of a section on the inventory overview.
- **Gear for appointments counts like the catalog.** Collecting gear for an appointment counts what partners have free over the appointment's days, the same way the catalog does. A partner on an older version shows nothing there until it updates.
- **Every lending request has a last day.** A request is always for a span of days, and its last day can no longer come before its first. A request without a last day is given its first day as its last during the update.
- **Calendar subscriptions show the meeting point.** Calendar subscriptions show the marked place as an appointment's location, and otherwise the first place filled in. Existing place fields named meeting point are marked during the update. The venue stays in the description of the entry. Waiting list invitations show the same place.
- **Requests outside Ember become procurements.** Where the association does not keep its gear in Ember, "Note down request" on the inventory overview records the request as a procurement of the association's piece. It carries the mark "Requested from the association". Requests to the association are offered only where it keeps its gear in Ember. Elsewhere the request chains on the movement chains page are hidden.
- **Member data and member documents are separate permissions.** "Read members" no longer includes reading member documents. "Edit members" no longer includes managing member documents, generating documents or asking for signatures. During the update, everybody who held a member permission is given the matching document permission, so the two can now be granted separately. "Read member documents" no longer opens the station's own paperwork, which needs "Read documents". Whoever reads only members or member documents therefore sees only documents assigned to a member in the document store.
- **Inventory checks and movements no longer create items freely.** Running inventory checks or managing movements no longer allows creating the association's items outside those flows. The pieces a check or a movement records itself are still created.
- **No notice about decisions on sign-ups.** Confirming or turning down a sign-up for an appointment or event group no longer notifies the people who run appointments. The member still gets their notice, and the sign-up list shows the decision.
- **The waiting list counter shows new entries.** The number beside "Waiting lists" counts the waiting entries a reader has not looked at yet, until they open the list. After the update, every waiting entry counts as new once.
- **Gap questions are written as one sentence.** Each gap word stands in square brackets where it belongs, for example "A C hose is [15 metres] long.", and the editor shows a preview with the gaps numbered. The answers follow from the sentence, so the number of gaps and answers always match. Gap questions carry the fixed title "Fill in the gaps.", and the catalog lists them by their sentence. Existing gap questions are converted during the update, and a run of underscores of any length counts as one gap. A gap without an answer is shown as [?] and has to be filled in before the question can be saved again.

### Fixes

- **Pieces of the wrong kind could be assigned to a lending request.** When gear was assigned to a lending request by hand, the selection offered every free piece of the inventory, whatever kind the request asked for. It now offers only pieces of that kind, or the one piece named.
- **Lending gear counted as taken on the wrong days.** A piece set aside for a loan next month could not be handed out or lent to anybody else in the meantime. A piece now counts as out only on the days of its loan, and lent gear until it is back. A block on an inventory or on the whole station still let its pieces be assigned to a request on the blocked days. Such pieces are now left out, by hand and when a request is approved. Loans, blocks and the gear for appointments also counted their days in UTC, so shortly after midnight gear could still count against the day before. Days now run from midnight to midnight in the station's time zone.
- **Lending refusals of partner stations on another server read as no answer.** When a lending station on another server refused a request or a step of one, such as a request for gear it does not offer, the page showed that the partner did not answer. Its reason now appears, as it does for a partner on the same server.
- **The note of a lending request was not sent.** The note written on the request form never reached the lending station. The note of the request list now arrives as the first message of each request.
- **A second place was missing from calendar entries.** When an appointment had both a place and a meeting point, calendar subscriptions showed one of them and left the other out entirely. The other place now appears in the description of the entry, in every subscription setting.
- **Single appointments in calendar subscriptions were written in UTC.** In the personal and the public subscription, one-time appointments were written in UTC, while series already carried the station's timezone. One-time appointments are now written in the station's timezone too, with summer and winter time as the date has them.
- **Hours on printed attendance sheets had the wrong number format.** In some cases, printed attendance sheets and reports showed hours with a decimal comma for an English station, or with a decimal point for a German one. The hours now follow the station's language, as they already did in the spreadsheet export.
- **The inventory page jumped back to the top.** After every change to a piece, the whole stock list loaded again and the place in it was lost. The page now stays where it was while it refreshes.
- **Appointment field lines were out of line.** In the appointment fields of an appointment, a template or an event group, the name, value and type of each line started at different places depending on the field's type. The lines now share fixed columns, so names, values and types stand under each other.
- **External inventory procurements brought station-owned pieces.** Marking a procurement fulfilled in an inventory that holds only the association's gear created a piece owned by the station. The piece now belongs to the association and stays at the station.
- **A tab could work in the station chosen in another tab.** With two tabs open in different stations, the older tab in some cases loaded or saved data in the station chosen last in the other tab, while it still showed its own. Each tab now keeps its own station.
- **Some mails showed the wrong lifetime for their link.** The mails for a password reset, for setting up a new account and for an accepted station application showed a fixed number of hours instead of the lifetime the instance sets. They now show the lifetime the link actually has.
- **Sidebar counters stayed behind.** The numbers beside the sidebar entries were only read again on some pages and often showed an old state until a reload. They now follow their lists after every change, on every page change, when the tab is shown again and once a minute.
- **Checklists without a selection stayed empty.** A checklist created without choosing roles, groups, tags or people got no members. Such a checklist now takes in every member of the station, and existing ones fill up on the next refresh.
- **The demo's picture question had no picture.** In the demo, the picture-and-text question of the showcase catalog asked to describe a picture that was never there. It now shows a distributor to name.
- **Gap questions lost their word list in tests.** A gap question set to offer its words as a list showed plain text fields when taking a test. Each gap offers the list again, in the same order as on the printed sheet.
- **A quiz catalog jumped back to the top after a change.** Deleting or saving a question emptied the whole catalog page while it refreshed, so the place in a long list was lost. The page now stays where it was while it refreshes.
- **Federation partners appeared to run an old Ember version.** The partner list showed a number that looked like the installed Ember version but was the version of the federation protocol. Two up-to-date instances therefore showed each other as an older release. The number is now labelled as the protocol version. Opening it lists the core protocol and every shared feature with the partner's version next to this instance's, and mismatches are marked in red.

## v26.26.5

Setting a password through the link in a mail confirms the address, so signing in works right after.

### Fixes

- **Some members could not sign in after setting their password.** In some cases a member set their password through the link in the setup or reset mail, and signing in was still refused because the address counted as unconfirmed. Following such a link now confirms the address, and where an address is still unconfirmed the sign-in page sends a new confirmation mail on request.

## v26.26.4

People who already belong to another station of the same instance can be taken in through the member import.

### Fixes

- **The member import passed over people from other stations.** A row whose address belonged to somebody at another station of the same instance was skipped, so that person could not be imported with their details. The row is now taken in with all its details, and the owner of the address is asked to link their account.
- **Saving a member's groups could be refused.** In some cases a member's groups could not be saved because a group filled by a rule had taken the member in after their page was opened. Groups filled by a rule are now left to their rule when the page saves.
- **Opening an appointment showed error G-026.** At stations with attendance switched off, event managers saw error G-026 alongside the appointment when opening it. The appointment itself was shown, and the error no longer appears.
- **Marking a member former could do nothing.** When the button was clicked right after the member page opened, confirming in the dialog did not mark the member former. The dialog now acts on its confirmation however quickly it was opened.

## v26.26.3

Imported dates are read whatever separates day, month and year.

### Fixes

- **Month-first dates in imports were refused.** A day such as 03-16-60, with the month first and joined by dashes or dots, could not be read in the member import or when creating appointments from a file. The date format is now an order of day, month and year, and dots, dashes and slashes are read alike.

## v26.26.2

Imported files have their date format recognised from all dates of a column, and the member import offers a choice of date format.

### Improvements

- **Date formats in CSV imports.** The member import and creating appointments from a file recognise the date format from all dates of a column, so 13/04/27 reads as 13 April. Days with dashes and day-first slashes can be chosen as a format. The member import offers the same date format choice as the appointment import.

### Fixes

- **Dates in the member import were not read.** A day written with dashes or a two-digit year, such as 11-04-24, was taken neither as join date nor as date field. Such dates are now read, and a two-digit year of a member never lies in the future.

## v26.26.1

Markdown files can be added to the wiki by upload and by import. A trial on the waiting list can be started again. Fields of an event group can fill in the attendance sheet of every appointment of the group.

### Fixes

- **Markdown files could not be added to the wiki.** Importing a Markdown file was refused, and an uploaded one did not become an article. Both ways now turn it into the same article, ready to edit.
- **The trial on the waiting list could not be started.** The confirmation kept loading the addresses the mail goes to, and its button stayed disabled. The same happened when withdrawing an entry. The addresses now appear and the step can be confirmed.
- **Event group fields could not reach the attendance sheet.** The event group editor offered only the usual fields and none of the attendance template's, so no field could be tied to the sheet. The template's fields can now be taken over, and each appointment fills them in on its own sheet with its own values.
- **A field could be offered twice for adding.** When the attendance template had a field named like a quick field, such as "Thema", the button to add it appeared twice. Only the attendance template's button remains, and the field it adds fills in the sheet.

## v26.26.0

Notifications and messages can arrive as push notifications on phones and computers, even with Ember closed. Groups and tags can fill themselves from rules over profile answers, age and membership, such as everybody whose JuLeiCa runs out within ten months. Full appointments and event groups put further sign-ups on a waiting list, and the first in line moves up when a place frees.

### New Features

- **Appointment places on a map.** "Location" and "Meeting point" now add place fields, and "On the map" next to a place opens a map to find, correct or remove its pin. The pin applies to every appointment naming the same place, and the appointment page shows it on a small map with a link to OpenStreetMap.
- **Push notifications on phones and computers.** Notifications and chat messages can arrive on a phone or computer even with Ember closed. Push is allowed per device under Profile → Notifications. A "Push" column there chooses which kinds are pushed, and devices can be tested and removed. Operators need no setup: push runs through the push services of the browser makers and can be switched off for the whole instance in the administration settings. The privacy notice gains a section on it.
- **Waiting list for full appointments.** Once every place of a date is taken, further sign-ups go onto a waiting list, and the first in line moves up on their own when a place frees and is told so. Whoever runs the appointment sees the list in order, can reorder it or move somebody up by hand, and chooses whether it follows sign-up time or the fairness score.
- **Alternatives and places in event groups.** A block of an event group can set a maximum beside its minimum, so "exactly one of two" offers alternatives to pick from. Event groups set places per appointment, an appointment of the group can set its own, and a full appointment is marked so members pick the free alternative or wait on the waiting list.
- **Groups and tags filled by rules.** A group or tag can take its members from a rule of checks on profile answers, age, membership and other groups or tags. Members join and leave on their own as answers change and dates come closer, and a preview shows whom a rule takes in before it is saved.

### Improvements

- **Editing and moderating chats granted apart.** Running the station's chats and moderating them are two separate permissions now, so reports can be handled without the right to open or close chats. Whoever could manage the station's chats keeps both.
- **Clearer notification settings.** A station that can send no mail, neither through a provider of its own nor through one shared by the instance, no longer shows the mail switch and the mail column. A note in their place shows that notifications cannot arrive by mail. When a station leaves the send times to the instance, the settings show how often the instance sends them.
- **Address search for the station and in the demo.** "Find on map" in the station location settings moves the pin to the typed address. A hint appears when only the street or the town was found. Nothing is saved until the location is saved. A demo instance looks addresses up on the public Photon server from the start, which can be switched off under Settings → Maps.
- **Sign-ups easier to handle.** On the registrations page, the declined answers of a date stay folded until opened. Opened, they show who declined and when, without the place ranking. Refusing somebody who already has a place asks first. A short message appears once a sign-up has been confirmed or refused.
- **Usual port shown for the mail server.** The mail settings name the usual port for the chosen encryption and point out a port that does not fit. The port is still saved as entered.
- **Partner members answer questions and hear about decisions.** Members of a partner station are asked the questions of a shared appointment, and the answers show beside their sign-up. Before signing up they see whether the date is full and can go onto the waiting list instead. They are told when the station holding it accepts or turns down their sign-up, puts it on the waiting list or moves it up. The same notice arrives when their own station confirms them.
- **Event groups easier to find and edit.** The appointment overview has a tab with every event group, its first and last date, its sign-ups and whether it was cancelled. In the event group editor each appointment shows its date with start and end and links to its own editor. A cancelled appointment is marked there. A new event group can be shared with partner stations in the same save that creates it.
- **Creating several appointments takes the whole template.** Places, waiting list order, questions, reminders, the minimum, the deadline, documents, files and sharing of a template now reach every appointment created at once. Whatever a template cannot hand over is named on the page.
- **Calmer appointment forms.** The forms of appointments, event groups and templates show the essentials and fold the rest into sections. Each section shows in one line what is set and opens by itself when something in it needs attention. Questions are always on the form. Adding one switches sign-up on, and sign-up stays on while there are questions. Files can be added while an appointment or event group is still being created.
- **One header on appointment and event group pages.** Both pages have Back, Edit and one menu that holds cancelling and deleting. The buttons stay on one line on a phone. An appointment can be deleted from its own page, and the confirmation lists what is deleted with it. The appointment page has an Attendance tab for whoever takes attendance.
- **Sign-up deadlines before the start.** Appointments and event groups close sign-up at a fixed time or at a span before the start, to the minute or at midnight. Templates hand on the span, and repeating appointments close and warn for each date on its own.
- **Open answers for every date of a series.** The dashboard lists each date of a repeating appointment that still waits for an answer, not only one-time appointments, and leads to that date.
- **Places per partner station for event groups.** A shared event group can let a partner station decide its own sign-ups, optionally with a number of places for the whole event group. Until now only shared appointments could do this.
- **A way back for a piece already sent.** Calling off an exchange whose old piece is already in the post or back with the association offers to plan its way back. A new hand-out then brings exactly that piece back to the member.
- **Ordering the replacement of a swap.** When nothing in the wanted size is in storage, a swap can wait for an order instead and is marked as ordered in the queue. The delivered piece becomes the swap's replacement, and calling the swap off keeps the order on its own.

### Changes

- **Member page: back to where it was opened, hand-outs planned.** The back button leads to wherever the page was opened from, such as an inventory's table. Opened directly, it still leads to the member list. On the inventory tab, a piece is planned for the member by default rather than handed over at once. What each choice does is shown behind an info icon beside it.
- **Map settings under Settings, with Photon as the address search.** The administration page for map tiles and the address search is found under Settings instead of Monitoring, at `/admin/settings/maps`. It offers Photon as the only address search, using the public server unless the address of a self-hosted server is entered. Nominatim, LocationIQ and Geoapify are removed. An instance that had one of them selected has no address search until Photon is chosen. The privacy notice gains a section on it.
- **Mail notifications are on by default.** Members without a mail setting of their own get notifications by mail as soon as the station or the instance can send mail, for every kind of notification. Mail settings members already had stay as they were.
- **Reply address at the top of the mail settings.** The reply address moved out of the box about the instance's mail providers to the top of the page, since it applies to all of a station's mail.
- **One word for each sign-up term.** The German names on appointments and event groups are made consistent: places, the sign-up deadline, confirming a sign-up and who may sign up each have one name. Repeating appointments are named the same everywhere.
- **Open sign-ups kept and decided in one place.** Sign-ups still waiting for confirmation are no longer declined when the deadline passes. Whoever runs the appointment is told once per date and decides them as before. The open sign-ups list each event group with waiting sign-ups once and lead to it. The count in the sidebar takes each such sign-up once.
- **Sharing appointments with partner stations.** Sharing appointments with a partner station on another server pauses until both run this version. When an appointment or event group is no longer shared with a partner station, the arrangement about that station's places is removed. Sharing it again starts with the station holding it deciding each sign-up.
- **Statistics moved to Monitoring.** The statistics page of a station is found under Monitoring at `/station/monitoring/statistics`. The statistics page of the administration is found there as well, at `/admin/monitoring/statistics`. Both dashboards are a single page again.
- **Minimum checked from midnight.** The minimum of an event group is checked from midnight the set number of days before its first appointment, a called-off first appointment included, as it already was for appointments.

### Fixes

- **Places not kept.** An appointment could take more sign-ups than it has places, which were shown but never checked. Places and the minimum typed while creating several appointments at once were not saved either. Sign-ups beyond the places now go onto the waiting list. Places and the minimum are saved with each appointment.
- **Badges of upcoming appointments wandered.** In some cases an appointment with a long description line showed its registration counts below the text instead of beside it. The description now wraps, so the counts stay beside it wherever there is room.
- **Consent asked twice after a policy update.** After the privacy policy or the terms changed, agreeing on the sign-in page did not count for the account, so the same question came again right after signing in. Agreeing before signing in now covers the account.
- **Installing Ember was not always offered.** In some cases the part of Ember that runs in the background was never started, so the browser did not offer to install Ember and saved files could open in the browser instead. It now starts with every page.
- **Delivery address shown for own mail servers.** The mail settings offered a delivery report address for a station's own mail server, which sends no such reports. It is no longer shown there.
- **Station chat permission without an icon.** In the permission picker, "Manage station chats" was the only group shown without an icon. It now has one like the others.
- **iPhones listed as Macs among sign-ins.** The list of sign-ins showed an iPhone as a Mac with the Apple desktop icon. It now names it iOS.
- **Closing a question could delete it.** On a list of questions, closing an opened question put its delete button right under the pointer, so a double click on the arrow could delete the question. The arrow now stays at the end of the line, with the delete button kept apart before it.
- **Failed loads looked like empty lists.** In some cases questions, reminders, partner sharing, partner sign-ups or the choice of event groups showed as empty when they could not be loaded. Saving the appointment then removed the questions, reminders or sharing. The page now shows that loading failed, and the editor shows no form.
- **Called-off dates looked open on the dashboard.** In some cases the dashboard showed a called-off date of a repeating appointment as an ordinary date. It is now marked as called off and no longer offers to decline.
- **Announcements of minimums and deadlines were off.** The announcement sentence about a minimum named the day the check runs as the last day to sign up. In some cases a deadline moved after its warning or notice was not warned or told about a second time. The sentence now names the day before. Warning and notice follow the deadline as it stands.
- **A planned hand-out asked for its piece again.** When a hand-out was planned with a piece already chosen, the step that hands it over still asked for a piece and could not offer the chosen one. The step now starts with the planned piece, which can be confirmed or swapped for another free one.
- **A member's gear shown incompletely.** A member's inventory tab did not show gear a running movement was about to bring them. The member's own inventory page counted a piece handed in for a running exchange as missing and did not show gear on its way. For readers who may see movements, such pieces now stand in their inventory with a link to the movement. The member's own page counts as the station does and shows gear on its way.
- **Gear could be used although it was spoken for.** In some cases a piece that was missing, on a running movement or set aside for a loan showed as free in the item lists. It could still be handed out, lent, moved or deleted. A piece on a movement now carries a badge leading to it, and the lists only offer pieces that can be handed out. Such actions are refused with a message saying why, and the self-check no longer offers them.
- **Ending a movement left pieces in the wrong place.** When an exchange of the station's own gear was called off after the old piece had been handed in, the piece stayed on the shelf and the member held nothing. Marking a member as former, or removing a swap on the attendance sheet, deleted the movement even when pieces had already changed hands. Calling off now asks whether to give the old piece back, with yes chosen. Such movements are closed and kept, and the sheet offers removal only before anything has moved.
- **Reported losses were not kept.** In some cases a piece reported missing counted as present again after the next change to it, without anybody finding it. A missing piece also still counted towards what a member has to hold, so no gap showed for it. A loss now stays until the piece is marked as found. The gap it leaves offers a hand-out.
- **Deleted members kept their gear.** When a member or an account was deleted, their gear stayed assigned and their running movements went on. Their gear now goes back to the store first, and their running movements are called off.
- **Inventory statistics counted some gear twice.** The inventory chart counted a missing piece on a member both as missing and as handed out, and lent or posted gear as available. Each piece is now counted once, with gear away from the station shown on its own.
- **Shift skipped only some questions.** Holding the Shift key skipped the question on only some delete buttons, and a few removals deleted stored data without asking at all. Shift now skips every plain question, and those removals ask first.

## v26.25.2

The backend image protects x86 servers against the Java4Shell vulnerability.

### Security

- **Protection against Java4Shell on x86 servers.** The backend image switches off the processor features of the Java runtime that CVE-2026-114938 affects, whenever it runs on an x86 machine. Servers on ARM are not affected and start as before.

## v26.25.1

Reported chat messages are found under Monitoring.

### Changes

- **Reported messages under Monitoring.** The page with reported chat messages moved from its own sidebar entry into the Monitoring section. Whoever looks after the station's chats sees it there without the station's other figures.

### Fixes

- **Overlong tiles under next appointments.** At some window widths the appointments on the dashboard overview and the partner appointments in the upcoming list were drawn far taller than their content. They keep their usual size again.

## v26.25.0

People who share a station can write to each other directly, in groups, and in chats the station opens for any of its people, such as a group together with its leaders. One date of a series, or a series from one date on, can be changed on its own, and saving a change can tell the people it concerns. Event groups such as the Jugendflamme group appointments into blocks, take one sign-up for all their dates and can be shared with partner stations. Shared appointments with a partner station on another server need both stations on this version.

### New Features

- **Messages and station chats.** Members write to each other directly, in groups or in chats the station opens for any of its people, such as a group together with its leaders, with mentions, reactions, reports and a daily mail for what is left unread (its hour is set with `messages.digestHour`). People can be blocked, guardians decide whether a member in their care has messages, and administrators can switch messages off for the whole instance.
- **Change one date or later dates of a series.** Saving a change to a series asks whether it applies to this date, to this and all later dates, or to all; the parts take their places and attendance sheets along, link to each other and count as one appointment in the statistics. Saving can also notify everybody concerned with an optional note, and partner stations pass it on.
- **Event groups.** An event group such as the Jugendflamme groups one-time appointments into blocks with one sign-up for all of them, and sets fields, category, attendance sheet, reminders, documents, files and agreements once for every date. Its page shows the sign-ups and the attendance per block with exports, comments and notes, and an event group can be shared with partner stations and is called off on its own when too few sign-ups are accepted.
- **Inventory parts switch off on their own.** Movements, lending, procurement, self-checks and inventory checks each have a switch under the inventory on Station → Modules. Associations can deny each part to their stations the same way as a whole module.

### Improvements

- **Short profile from more places.** The names of news authors open the short profile, and the short profile has a button to write a message.
- **Restricted appointments say whom they are for.** In the list of upcoming appointments, an appointment only some members see names who may see it next to its lock, and still names who may sign up where that is fewer.
- **New start times show on save.** The save dialog says how many people holding a place are told a new start time, which now also reaches series dates. Somebody who is also told about the change gets one message instead of two.
- **Switched-off modules are gone everywhere.** Notifications, permissions and requirements of a switched-off module take no effect until it is back, and nothing is deleted. Partner stations and the public see nothing of it either, also where only the association denies it.
- **Batch appointments entered one by one.** Besides a schedule and an imported file, appointments can be written down row by row, each with its date, times and an optional title.
- **Registration questions can carry a description.** Like a profile field, a question asked when signing up for an appointment or an event group can carry a short explanation, shown under the question while answering.
- **First steps remember what is known already.** On joining a further station, first steps that teach how the application works and were already done or skipped on another station are not asked again. Steps that belong to the station, such as its profile questions and notifications, stay.
- **Fields can take two thirds or a quarter of a row.** Besides a third and a half, a profile, attendance or appointment field can take a quarter, two thirds or three quarters of a row, picked with a slider instead of a list.
- **Appointments can be copied.** "Copy" on an appointment or in the list of appointments opens a new one with everything of the original filled in, ready for a new date. Sign-ups, attendance and comments are not copied.
- **Questions can wait for any answer.** A profile question can be shown only once a choice or text question is answered, such as a licence expiry date once a licence class is chosen. The licence template asks the class as a choice of B, BE, C and CE.
- **Groups of questions are ticked as one.** In the list of profile questions a group has one box in its header that ticks all of its questions, and the questions inside carry none. The explanations on the members configuration page sit behind info icons.
- **Unreadable requests name their field.** Where the server cannot read a value a page sent, the message now names the field it stopped at.
- **The end moves with the start.** Changing the start of an appointment, an attendance sheet, a form or a test moves its end by the same amount, so the length stays the same. Moving an appointment to another day no longer needs the end changed as well.
- **The weekday follows the start date.** A repeating appointment takes the weekday of its start date until another weekday is picked.
- **Reminders for open invitations.** A family that has not answered an invitation from the waiting list is reminded once a week, with only the dates still ahead. On lists that send mail, the station is notified once every offered date has passed without an answer, and the entry shows that no date is left.
- **Attendance status on sheets to sign.** A sheet exported for signing can show the recorded status of each person and the count of each status. A new switch in the export dialog turns it on.
- **Searching past attendance.** The past attendance page can be searched by title or template and loads older sheets on request instead of all at once. The quick search finds past attendance sheets as well.

### Changes

- **The introduction tour is part of the first steps.** The bar at the bottom of the dashboard is gone. The walk past the main areas is now the first of the first steps, shows only areas that are switched on, and is remembered per person instead of per browser.
- **Conditions stay inside their group.** A question in a group of questions can only be shown behind a question of the same group. An existing question that depends on one outside its group is marked in its editor and has to get a new condition on its next change.
- **Shared appointments need this version on both sides.** Between a station on this version and a partner station on an older one on another server, shared appointments, signing up for them and their comments stop working. They work again once both run 26.25.0.
- **A tidier appointment form.** Creating and editing an appointment or an event group is one form in the order it is filled in, with Save at the end and explanations behind a hint icon. Fields of appointments and attendance templates take one line each, with their settings behind a button.

### Fixes

- **The question dialog's scroll bar covered its switches.** In some cases the scroll bar of the dialog for creating or editing a profile question lay over the switches. The dialog now leaves room for it.
- **Short profiles show only what the reader may see.** After signing in as somebody else, switching profile or losing a right without reloading the page, a short profile already opened could still show private tags. It is now loaded again for whoever is looking.
- **Words instead of raw values.** In some places technical values showed instead of words, such as the answer to a waiting-list invitation, a module the cluster switched off, member types in the station setup and mapped values in the member import, and the last setup step missed its hint. They now read in the interface language.
- **Switched-off modules stayed reachable.** Pages of a switched-off module still opened from a saved link, and the documents and the public wiki stayed open when only the association had switched them off. Every page of a switched-off module now says that this part of the station is switched off.
- **Two closing warnings at once for one appointment.** In some cases an appointment whose sign-up closed within a day of being set up or changed sent two warnings at once, one for three days and one for one day. It now sends the nearer one only, as event groups do.
- **Creating appointments in a batch failed or misread files.** An imported file with an unusual date column or a two-digit year produced appointments at the time of the import, a registration deadline made the whole batch fail, and the file picker looked unstyled. Files are now read as given with unreadable lines named, the deadline is sent correctly, and the picker matches the other imports.
- **Name colors lagged behind group changes.** In some cases a new group or tag color, or a new group membership, did not show on names in lists and comments while people kept looking at them. Names now take the change as soon as it is saved.
- **Questions inside a group can be moved again.** Moving a profile question within its group had no effect, and the question jumped back to its old place. The new order is now kept on every form that asks the group.
- **Switching modules at the same time undid each other.** When two managers switched different modules within moments, the second change could switch the first one back. Each switch now changes only its own module.
- **Clearer date and time fields on phones.** On phones, a date with a time opened a calendar followed by a clock that did not say what it was for, which read as the end being asked for when only the start was changed. The day and the time now have a field of their own, each with one picker.
- **Past dates could still be accepted.** The answer page of an invitation still offered dates that had already begun, and they could be accepted. Only dates still ahead are offered now, and an invitation can no longer name a date that has begun.
- **Invited dates read as one block each.** In the invitation from the waiting list and in the mail with other dates, every line of a date stood in a box of its own, so name, day, time and place looked like separate dates. Each offered date now stands in one box.
- **Former members printed as numbers.** An exported attendance sheet showed people who had left the station as a bare number. They are now left off the sheet and out of its counts.

## v26.24.2

Appointment templates carry sign-up rules, files, starting values for the attendance sheet and sharing with partner stations. The upcoming list's "Registration open" filter shows only dates that can still be signed up for.

### Improvements

- **Templates carry sign-up rules.** An appointment template sets the sign-up deadline as days and hours before the start, a minimum of sign-ups and how many days before each date it has to be reached, and how many days before each date sign-up closes. An appointment made from the template takes them over and counts the deadline from its own start.
- **Templates carry files, field values and sharing.** A template holds files from the station's media library, starting values for the fields of its attendance sheet and the partner stations it shares with. Appointments made from it take all of this over, the sharing only where the person may share appointments with partner stations.

### Fixes

- **Closed sign-ups no longer count as open.** With "Registration open" switched on, the upcoming appointments also listed appointments whose sign-up deadline had passed. The list now shows only dates that can still be signed up for.
- **Appointment templates format their description.** The description of an appointment template was a plain text field, while appointments offer formatting. Templates now use the same editor.
- **Templates pass on their participant limit.** An appointment created from a template came without the template's participant limit. The limit is now taken over with the other settings.

## v26.24.1

Every count on the overview opens the matching list, and failed mails can be read and acknowledged. The manager of a station that waits can be reminded, also automatically. The account list filters over every account. The statistics show how many people use the instance each day and how it grows, recorded from this version on. Buttons that could only end in a refusal are gone or explain themselves. The problem log is kept across restarts, can mute what is known and shows the log lines around a problem. Those lines can go to a beacon on request, with names and addresses replaced.

### New Features

- **Usage and growth over time.** The statistics show how many people use the instance each day and how accounts, members, stations and records grow, recorded from this version on. People are counted by member type, attendance appears per month and federation has a section of its own.
- **Reminders for station managers.** The manager of a station that waits can be sent the invitation again or a reminder to finish the setup, from the station list and the station page. The manager is also reminded automatically after 7 and after 21 days of waiting, counted from the update for stations that were already waiting.

### Improvements

- **Account filters cover every account.** Filters and sorting on the account list apply to all accounts instead of the page on screen, and the list can be filtered by confirmed address. The setup or confirmation mail of an account can be sent again from the account's details.
- **Overview counts open their records.** Each count on the overview opens the matching list, such as the unconfirmed accounts or the stations waiting for setup.
- **Failed mails can be read and acknowledged.** The mail log lists every mail that did not arrive with its reason, including bounces and spam reports from a provider, and counts the stations' failures per station. Acknowledging a mail ends its warning, and one the instance gave up on can be sent again.
- **A clearer station list.** Stations show their logo, state, member count and manager, can be filtered by state and can be shown as tiles or as a table.
- **Monitoring shows what is waiting.** The Monitoring entry in the sidebar counts open problems, reports and failed mails, and the count updates while moving between pages.
- **The problem log survives a restart.** Warnings and errors are stored and kept until they have not happened for 30 days, set by the new `metrics.problemRetentionDays` config key. A resolved problem that happens again is open again and shows how often it came back.
- **Problems can be muted.** A muted problem keeps counting but never shows as open again and is never forwarded on its own. Problems can also be deleted right away.
- **Log lines around a problem.** Where the application log is stored in the database, an opened problem shows the lines of its thread from 30 seconds before to 5 seconds after it, with its own line marked. All threads and each of its last five occurrences can be shown on request.
- **Problems can go to a beacon with their log lines.** Sending a problem by hand offers to include the lines around it, shown in the preview exactly as they leave. The new beacon switch "Send log lines automatically", off by default, adds them to problems forwarded on their own.
- **A beacon shows the lines sent with a fault.** Each entry of a beacon's fault log opens with the log lines every instance sent, by instance and occurrence.
- **Console logs a log collector can read.** The new `LOG_FORMAT` environment variable set to `json` makes the backend write one JSON object per log entry to the console, stack trace included. Collectors such as Loki then keep the trace with its line instead of storing every line on its own.
- **Failed database queries say what failed.** The log line of a failed query carries the database's own error instead of only "Database query error".
- **The picked probe date on the waiting list.** The waiting list shows in its own column which date someone picked to come to the probe, with the appointment and the time they were asked for, and can be sorted and filtered by it. Before, it stood only on each entry's page.
- **Who comes to the probe on the appointment.** The page of an appointment lists who from the waiting list picked that date, with their time and list, for those who may read the waiting list. They stay off the attendee lists.
- **Group member types warn while they are chosen.** Narrowing a group to member types lists the members who no longer fit right away, and the save button takes them out of the group.

### Security

- **Less about people reaches a beacon.** Everything sent to a beacon about a problem has mail addresses, IP addresses, long identifiers, passwords and tokens written as a setting, and the names of this instance's accounts replaced. Before, only mail addresses were.

### Changes

- **Refusals are listed apart from faults.** Requests that were refused on purpose appear in the problem log under their own filter, most frequent first, one entry per page of the application and kind. They never count toward the waiting number and never go to a beacon.
- **Unknown addresses no longer appear in the problem log.** Requests to addresses the application does not have are answered as before but no longer recorded. "Not found" on a real page counts once per page instead of once per record.
- **Acknowledge becomes Resolve.** Problems are resolved instead of acknowledged, and "Resolve all" applies to faults or to refusals, whichever is shown.
- **The new sessions chart is removed.** The chart counted sign-ins and lost past days as sessions ended. People per day replaces it.
- **A deleted station takes its mail log along.** The mails of a station are deleted with the station instead of staying behind as mails of the instance.

### Fixes

- **A second attendance template with the same name failed.** Creating or renaming an attendance template to a name another template of the station already had ended in an error. It is now refused with a message saying the name is taken.
- **Stack traces said "at" twice.** Every line of a stack trace in the problem log and the stored application log started with "at at". Each line now says it once.
- **Associations counted as stations awaiting setup.** The overview and the statistics counted each association as a station that still had to be set up. They count stations only.
- **Accounts without an address counted as unconfirmed.** Accounts made for people without an email address raised the number of unconfirmed accounts, although they can never confirm one. They are no longer counted.
- **Self-registration offered to members it was not meant for.** The sign-up button showed on member questions limited to a group, member type or tag, also for members outside it, and the click was then refused. It now appears only for members who may sign up, and an appointment past its registration deadline says so.
- **Deleting a yes/no question others depend on failed.** Deleting such a question, or giving it another type, was refused with advice to reload the page. The dialog now names the dependent questions and can remove their condition in the same step, keeping their answers.

## v26.24.0

Attendance can credit time spent before and after an appointment, and the report counts those minutes in each person's hours. A member's equipment is handed out and taken back on the member's own page, which opens with the tabs each reader may see. Tabs on the main pages can be linked by their address. Missing equipment stands among the pieces a member holds and is handed out from a searchable window. The German interface uses one name for equipment movements throughout. Appointments that need a sign-up can be declined, which ends the reminders that registration is closing. Appointment managers are notified about every new conversation on an appointment. Signatures can be collected in person from trial users and members without a login, confirmed by the account of whoever collects them. Templates say for whom they are meant, wherever a document is made from them. Procedures are about one member, run by groups, member types or tags, and can ask that member and their guardians to sign a document as one of their steps.

### New Features

- **Preparation and follow-up time counts in attendance.** An attendance template can credit chosen people with minutes before and after an appointment, such as a youth leader who sets up the room. Each sheet copies these rules and can correct them or leave one person out, and the report, its printouts and the spreadsheet count the minutes in each person's hours.
- **Signatures collected in person.** A member with the new permission "Collect signatures in person" picks someone from a list of open signatures or makes a document from a template, then hands the device over to read, agree and draw. The witness confirms with their own account, and the signature record and the verification page name the witness beside the person who signed.
- **Whom witnesses reach can be narrowed.** Right under the permission, a station can limit its witnesses to some of its members and trial users, for example to trial users or one group. Without a choice they reach all of them.
- **Signing in person right after generating.** After a document is made on a member's page, the step that asks for signatures also offers "Sign in person". Nobody is notified, and the witness flow opens at the document's first signature.
- **Procedure steps that ask to sign a document.** A step of a procedure template can ask the member the procedure is about, or their guardians, to sign a document made from a document template. The document is made and asked for once the steps before it are done, and the step ticks itself when it is signed, confirmed on paper or waived.
- **Withdrawn signatures reopen their step.** When the agreement to a step's document is withdrawn, the step is open again. If the procedure was already resolved, whoever resolved it is notified.
- **Procedures are about one member.** Every new procedure names the member it is about. That member and their guardians read its public steps under "About me" and sign its documents from their open signatures.
- **Appointment managers hear about new comments.** Every new comment that starts a thread under an appointment notifies those who manage appointments, also when it comes from a member of a partner station. The notification has its own row in the notification settings, and a manager mentioned in the comment only gets the mention.

### Improvements

- **Appointments that need a sign-up can be declined.** The appointment page, the upcoming list and the dashboard offer "Sign off" while registration is open. Whoever signs off or gives up a place gets no more reminders that registration is closing, and can sign up again while it is open.
- **Tabs can be linked.** The address names the open tab on member, appointment, test, template and form evaluation pages, so a link or a bookmark opens the same tab, such as `/station/members/detail/12#inventory`.
- **Member pages open with the tabs a reader may see.** Each tab of a member's page appears for those allowed to see its content, and the page opens as long as one is left. Someone who may see the inventory but not member profiles opens a member's page with its Inventory tab.
- **Procedures start from a template.** Creating a procedure first offers the station's templates, and a template asks only whom the procedure is about and when it is due. An empty procedure still opens the full form, which can load a template and change it.
- **Signature requests name the procedure.** Requests, reminders and open signatures say which procedure a document belongs to. Two days before a procedure is due, everybody who still has to sign one of its documents gets one more reminder.
- **Pages show their loading indicator in the middle.** While a page or a section loads, its spinning wheel stands centred on a line of its own instead of in the top left corner.

### Changes

- **A member's equipment lives on the member's page.** The separate member inventory page is gone, and every member name in the inventory leads to the Inventory tab of the member's page. That tab gains scanning to hand out, "Ask for everything back" and the member's movements, and its buttons follow the inventory permissions instead of the right to edit members.
- **Missing equipment stands among the held pieces.** On a member's Inventory tab, each missing piece shows as a card in its inventory's group instead of in a list above. Handing it out opens a window that searches the free pieces of that inventory, the chosen size first, or creates a new one.
- **Equipment movements have one name in German.** The German interface, notifications, refusal messages, export file names and help center call a movement by the same word everywhere, the one the sidebar already used.
- **Procedures are run by a managing party.** Instead of a list of assignees, a procedure names who runs it: groups, member types, tags or members named one by one, and a template can set a default. Existing assignees stay on as members named one by one.
- **Procedures from sign-ups are made per person.** Making a procedure from an appointment's sign-ups starts one for each person who holds a place, about that person, all run by the same managing party. Before, everybody shared one list of steps.
- **Templates say for whom they are meant.** "For whom" no longer belongs to self service alone and applies wherever a document is made from the template: by managers, for several members at once, in person, for appointments and by members themselves. Only fitting templates are offered for a member, and documents made for several members list those a template is not meant for as not made.

### Fixes

- **Guardians see which signature is theirs.** A guardian whose child signs through the guardian's account saw the same document twice on the open tasks page, with the same text. The two cards now say which one the child signs and which one the guardian signs as guardian.
- **Partner appointments after midnight showed the day before.** In some cases, an appointment of a partner station that starts shortly after midnight was listed under the previous day, and signing up for it or withdrawing could fail. The date now follows the station's clock, as it does for the station's own appointments.
- **Table date filters match the shown day.** In some cases, an entry made shortly after midnight showed one day in a table while its date filter counted it under the day before. The filter now uses the day the table shows.

## v26.23.5

Repeating appointments keep their time of day after the clocks change.

### Fixes

- **Repeating appointments were an hour off in winter.** In some cases, a repeating appointment set up in summer time showed the wrong time once the clocks changed, on attendance sheets, generated documents, equipment planning and in subscribed calendars. Its time of day now stays the same on the station's clock throughout the year.

## v26.23.4

An invitation from a waiting list can offer several dates to pick from, and the station can write to the family when it offers other dates, starts the trial or takes someone off the list.

### New Features

- **Invitations can offer several dates.** An invitation from a waiting list can offer up to five appointments, each with its own arrival time, and the family picks the one that suits on the invitation page or says that none of them do. The station sees which date was picked on the entry and in the notification.

### Improvements

- **Other dates are offered in one step.** When the dates of an invitation do not suit, "Offer other dates" replaces them with new ones and a note, and the family gets them by mail or on the entry's page without the entry going back to waiting first.
- **The station can write to the family.** Starting the trial and withdrawing an entry take an optional message, mailed to the family when the waiting list sends mail, and the message for the trial also stands on the entry's page while the trial runs. Invited entries can now be withdrawn directly as well.

## v26.23.3

Profiles no longer ask members to fill in fields they cannot fill in.

### Fixes

- **Profiles listed an age as missing.** A required field that was turned into an age, a heading or a spacer stayed required, and members without a value saw it in the list of missing fields on their profile, with no way to fill it in. Such fields are never required now, and the profile no longer lists fields the member may only read either.

## v26.23.2

The attendance check keeps its status buttons in the same place for every member.

### Improvements

- **Attendance check buttons stay in place.** In the attendance check, open swaps and found items of a member stand below the buttons instead of above them, so present, absent and declined stay in the same place from one member to the next. A recent birthday still stands beside the name.

## v26.23.1

Profile fields can be shown only when a yes/no question is answered yes, and fields that belong together can be grouped. An open procurement shows when a matching piece already lies in the station's storage and can hand it out right away. Every swap asks why in the same way, with the current size next to the wanted one, and the sections of the sidebar open in a new tab again.

### New Features

- **Profile fields can depend on a yes/no question.** A profile field can be set to show only when a chosen yes/no question of the same profile is answered yes, and it is only required then, so the JuLeiCa expiry date is asked only of people who have a JuLeiCa. A member who is not asked the yes/no question sees the field as usual, and the JuLeiCa template and the performance badge template set this up right away.
- **Profile fields can be grouped.** Fields that belong together, such as an address, form a group: they are always asked of an audience together and stand together in its order on every form, optionally under the group's name as a heading. Templates with several fields create their group right away with the fields side by side, such as street and house number on one line, and dissolving a group keeps its fields and answers.

### Improvements

- **Procurements are served from storage.** An open procurement for a member shows how many pieces of the ordered inventory and size lie free in the station's storage. "Hand out from storage" picks one of them, starts handing it to the member as a movement and marks the procurement fulfilled.
- **Every swap asks why in the same way.** Starting a swap from a movement, a member's gear, the own gear, a possessions check or a self-check offers too small, too large, broken or another reason in own words, with an optional note. Each reason preselects one size up, one size down or the same size, shown next to the current size, and the choice can still be changed.
- **The owner of a piece in a mixed inventory can be changed.** A piece of a mixed inventory can be given to the station or the association when editing it while it lies in the station's store. Handing out a new piece in a mixed inventory asks whose it is.
- **Requests and loss reports work without the association in Ember.** A station whose association does not use Ember can request gear from it and report its gear missing, and the station confirms the association's steps itself.

### Changes

- **The self-check has a single swap button.** "Does not fit anymore" and "Is broken" on a piece of the self-check are replaced by one "Swap" button, and the reason is chosen in its dialog.
- **The association's gear is named the same everywhere.** A piece of the association reads as the association's whether or not the association uses Ember, without the added "not in Ember".

### Fixes

- **New gear handed out in a mixed inventory always belonged to the association.** Handing out a newly created piece from a mixed inventory recorded it as the association's, even where the station meant its own. The owner is now chosen when handing it out.
- **Sidebar sections could not be opened in a new tab.** The sections in the list of all sections ignored a middle click or a click with a modifier key. They are now links that open their first page in a new tab like any other link.

## v26.23.0

Document templates can ask the person generating a document for details that the member's data does not hold, such as the date of a change or which of several boxes applies. Word forms with fields to fill in become PDF templates that keep their look, so a paper form such as a change notification is filled out in Ember. Check marks of existing PDF templates keep following the member's data and can now also be ticked by hand. Families on a waiting list take part in the trial from its first day. Guardians get their account when the trial begins, follow it on their start page and can end it themselves. An invitation always names an appointment, shows where the mail goes before it is sent and can carry a personal note.

The sidebar shows one section at a time and stays short however many modules a station uses. Every section opens on its main page and lists all its pages, so nothing is reached only by clicking a section's name. The foot of the sidebar switches between stations, associations, the own account and the instance administration, each with the number of things waiting there. The header keeps the search and the account menu, and the help center joins the round buttons at the bottom right.

### New Features

- **Templates ask when a document is generated.** A template can ask for a text, a date, a number, an entry from a list or a tick, each within limits such as a latest day or a longest text, and prints each answer wherever it names it. Each question can suggest its answer from the member's data, which is then the answer in self service and in runs for many members.
- **Word forms become PDF templates.** A Word form with fields to fill in becomes a PDF template that looks like the original, with member data where a field's label is recognised and a question for every other field, list and check box, each printing in the font and size of the form. A font that is not uploaded is replaced by one chosen before converting, in a weight and size that keep its look and its lines, and a preview shows the original beside the result, both filled with example values.
- **Guardians take part in the trial.** When a trial begins, the guardians of the waiting list entry get their account and can sign in, take the child off appointments and see the trial on their start page with the visits so far. They can end the trial there themselves, which deletes the accounts made for it unless they are still needed, and the station is notified.

### Improvements

- **Text fields can keep their size.** A text field of a PDF template can print a long value at its full size and let it run on past the field, instead of making it smaller. Fields of templates made from a Word form start this way.
- **More fonts come with every installation.** Carlito and Caladea set text exactly as wide as Calibri and Cambria, and Open Sans stands in for fonts such as Frutiger. All three can be chosen for letters and fields, and importing a Word form set in Calibri, Cambria, Arial or Times New Roman offers the matching one first.
- **Invitations name their appointment and recipients.** An invitation can only be sent once an appointment is picked, and the dialog lists the addresses the mail goes to, or says that nobody is written to. The appointment picker shows the start time next to the date.
- **Invitations carry a personal note.** A note written when inviting stands in the mail and on the page where the invitation is answered. The note given with an answer is shown in the notification the station receives.
- **Open sign-ups are listed per date.** Under Events → Registrations, each date of a recurring appointment has a block of its own with its date in the heading. The list shows when each person signed up instead of the appointment's date.
- **The quick search offers what the sidebar shows.** The quick search finds every sidebar page the reader can open, including the station's boards and the steps of the first setup.

### Changes

- **Check marks can be ticked by hand.** The check marks of existing PDF templates became questions that follow the member's data as before, so self service and runs for many members tick what they ticked before. A manager generating a single document can now tick or clear each of them.
- **The sidebar shows one section at a time.** Opening a section replaces the list with that section and opens its first page, and "All sections" at the top leads back. A page opened by a link, a bookmark or the quick search shows the section it belongs to.
- **All sections at once remains a choice.** Under Account → Appearance, the sidebar can list every section at once and open them in place, as before. The choice belongs to the account and holds on every device.
- **Every section lists its main page.** The member list, the upcoming appointments, the own documents and the other pages a section's name used to open are the first entry of their section. A section left with a single page for a reader shows as that page.
- **Places are switched from the sidebar.** The foot of the sidebar shows the current place and opens a list of every station, association, the own account and the instance administration, with the number of things waiting in each. The station switcher and the administration, association and station buttons in the header are gone.
- **The help center moved to the bottom right.** The help center opens from a round button next to the bug report, so the header keeps only the search and the account menu.

### Fixes

- **An invitation could be sent with a single key press.** The invitation dialog opened with the send button selected, so pressing enter sent the mail at once, even without an appointment. The dialog now opens on the appointment, and sending waits until one is picked.
- **Notification mails show readable descriptions.** The description of an appointment arrived in notification mails with its formatting marks, such as asterisks and hash signs, and at full length. It now reads as plain text, and a long one is cut short with a "Read more" button.
- **A moved station showed its whole sidebar to some members.** In some cases a member who does not administer a station that moved to another installation saw the full sidebar next to the notice about the move. They now see only the notice.
- **The quick search offered pages that no longer exist.** A few quick search entries, such as security and sessions under the station profile, led to a missing page. They are gone.
- **The members a guardian looks after showed no profile data.** On a guardian's member page, the members they look after appeared with every profile field empty. Their answers now show as they do for guardians.

## v26.22.6

The fields of an attendance template and of a waiting list are edited in place, the way the fields of an appointment are. Appointments created in a batch keep the time of day that was typed and offer only the fields of the chosen attendance template.

### Improvements

- **Attendance template fields are edited in place.** The fields of an attendance template are written in the list itself, like the fields of an appointment: name, type, settings and width stand in each field's card, a field is dragged to another place in the list or in the preview, and all fields are saved with one button.
- **Waiting list fields are edited in place.** The fields of a waiting list are written in the list the same way and saved together, instead of through one dialog per field.
- **Loading an appointment template comes first.** When creating appointments in a batch, the choice of an appointment template stands at the top of the first step, above the details it fills in.
- **Batch appointments show their time.** The table of appointments about to be created shows the start and end time next to each date.

### Fixes

- **Batch appointments stood at the wrong time.** Appointments created in a batch, from a schedule or from an imported file, were placed hours away from the time that was typed, by the difference between the reader's clock and UTC. They now keep the typed time of day in the reader's own time zone, across a clock change too.
- **A batch offered the fields of every attendance template.** When creating appointments in a batch, "Take over from the attendance template" listed the fields of all the station's attendance templates. It now lists only those of the template chosen for the batch.

## v26.22.5

Formatted text in page and news blocks is shown formatted again instead of as raw text. Event highlights show when the event ends and keep long descriptions short.

### Improvements

- **Event highlights show the end time and a short description.** The event highlight block shows when the event ends next to when it starts. Its description is cut to a few lines by default, and a setting of the block shows it in full.

### Fixes

- **Some blocks showed formatting marks as text.** Descriptions in the event highlight, event recap, quote, tabs, blog subscription, form, quiz and member spotlight blocks, and on an appointment page of a partner station, showed asterisks and hashes instead of formatting. They are now displayed formatted.

## v26.22.4

The day a member joined is visible in the member list and on the member's page, and can be taken over when importing members. Members open from the list in a new tab. The menu no longer stays stuck over the page on older tablets.

### Improvements

- **The join date is shown and can be imported.** The day a member joined is offered as a column of the member list, shown on the member's page and can be mapped from a column when importing members.
- **Member pages open in a new tab from the list.** The view and edit buttons of the member list are links, so a member opens in a new tab with the middle mouse button or the context menu.
- **Movements open in a new tab from their list.** The button that shows the course of a movement is a link, so a movement also opens in a new tab.

### Fixes

- **The menu stayed open on some tablets.** On some older tablet browsers the menu covered part of the page and could neither be closed nor collapsed. It now slides away there as on other devices.

## v26.22.3

Notifications opened from a mail, a feed or the app count as read, and read notifications stay out of the next mail. Earlier notifications can be shown again below the unread ones. The German interface calls the start page "Übersicht".

### Improvements

- **The letter editor shows the letter's text size.** Header, body and footer of a letter template show their text in the size the letter prints it in, and follow the page setting as it changes. The text size of the page can be set back to the default in one click.
- **Media files can be dragged into folders.** In the media library a file can be dragged onto a folder in the sidebar, onto a folder tile or onto a step of the path above to move it there. Dragging one of several selected files moves all of them.
- **Pasted Ember links read as their title.** Pasting the address of a news entry, an appointment, a wiki article or a page, of the station or of a partner station, into the text editor puts in a link named by its title, or by the name of the page. Undo brings the address back, and links to other sites stay as pasted.
- **Line height and letter spacing in the text editor.** A new spacing button sets the line height of paragraphs and the spacing between the letters of selected words, each in a few fixed steps. Pages, articles, news and printed letters show both the same way.
- **Pictures can stand left, centred or right.** A picture block that is narrower than its column, for example with a maximum height, can be aligned to the left, the middle or the right, with its caption on the same side. Pages, articles, news and printed letters all show it there.
- **Earlier notifications can be shown again.** A button below the unread notifications lists the ones already read, among the 50 most recent. It works on the start page and on an association's notifications page.

### Changes

- **The start page is called "Übersicht" in German.** The German interface and help center name the start page "Übersicht" instead of "Dashboard".
- **Creating documents has its own menu entry.** Documents members create for themselves from the station's templates moved from My Documents to Documents → Create yourself, where a created document opens right away. My Documents shows one tab per person for guardians, their own and each child's, with a larger search field above the list.
- **Saving shows on the save button.** Document templates, a station's use of an association template, pages, checklist membership and answers per appointment date show saving and saved on their button instead of a pop-up message. Settings that save as soon as they change, such as the instance settings and an association's public wiki, show the same status beside them.
- **Appointments show their time first.** The general information of an appointment shows begin and end above the description, and the attendance template takes a row of its own.
- **Paragraphs sit closer together.** News, pages, articles and the help center show less space between lines and between paragraphs, so a new paragraph no longer looks like an empty line.
- **Text sizes are given in points.** The text editor sets words in a size in points from 5 to 72, as letters already do. Texts sized in pixels before keep their look and are stored in points once saved again.

### Fixes

- **Document previews could not be zoomed or moved.** The preview of a template, of a generated document and of a bulk run showed no zoom controls, and a zoomed document could not be dragged with the mouse. Every document view now zooms and can be dragged when zoomed in.
- **Documents had no icon in the permission picker.** The documents permissions were the only group in the permission picker shown without an icon. They now show the documents icon.
- **The document store showed no previews.** Every document in the store showed only a file icon, although a preview had been made for it. The store shows the previews again.
- **Document tiles had uneven widths.** In the document store a long title stretched its tile and left wide gaps between tiles. Tiles now fill their column, and long titles wrap.
- **An open document named nobody it belonged to.** Under My Documents an opened document said it belonged to no member, although it was listed as the document of a person. It now names that person.
- **The default font was missing from the fonts page.** The font documents print in by default, such as Berlin Type, was offered in every font picker but not listed on the fonts page. It now heads the list of available fonts with a sample.
- **Empty lines disappeared from texts.** Lines left empty on purpose in news, pages, articles and letters were removed on saving. They are now kept and show as empty lines on the page and in printed letters.
- **Read notifications were mailed anyway.** A notification already read in the app still appeared in the next notification mail, and a guardian received news on a child's behalf that they had already read themselves. Read notifications now stay out of the mail, while a child's own copy stays unread for the child.
- **The back button of an appointment led to the wrong list.** For the event management, the back button of an appointment always opened the events overview, wherever the appointment had been opened from. It now returns to the page before, or to the upcoming appointments where there is none.
- **Opening a notification from a mail or a feed left it unread.** Following a notification's link from a mail or a feed reader did not mark it read. Opening it now marks it read, also after signing in first.

## v26.22.2

The notification settings name every mail provider a member's mail may go through, each with its privacy notice. The instance's mail providers can be given a name and a privacy notice for members. Guardians receive one notification mail for themselves and the children they look after.

### Improvements

- **Every mail provider is named in the notification settings.** Where mail can go out through several providers, the notification settings list all of them in the order they are tried, each with its privacy notice. Switching on mail names all of them as receiving the address.
- **The instance's mail providers carry a name and a privacy notice.** Under Settings → Mailing each provider of the instance takes a name and a privacy notice address, shown to members of every station that sends through it.

### Fixes

- **The mail provider was named "Unknown".** For a station sending only through the instance's providers, the notification settings named the provider "Unknown". They now show the name given for it, or the kind of provider where none is given.
- **Guardians received the same notification several times.** A guardian got their own notification mail and one more for each child without an email address, often with the same news in each. They now get one mail, which lists each notification once and names the child on items meant only for a child.

## v26.22.1

Notification mails show the station's logo, write dates the way the reader's language does and link to the right settings page.

### Fixes

- **The settings link in notification mails led nowhere.** The link at the bottom of a notification mail opened a page that does not exist, and for associations it pointed at a station page. It now opens the notification settings of the station or association the mail comes from.
- **Station mails showed no logo or a broken one.** The station's logo at the top of a notification mail never loaded, and mails about applications and waiting lists showed none at all. These mails now show the station's logo where it has one.
- **Dates in notification mails and feeds were hard to read.** Dates appeared as 2026-10-17, in German too. They now read as 17.10.2026 in German and Oct 17, 2026 in English.

## v26.22.0

Stations turn their own templates and those of their association into documents for their members: letters written in blocks like the station's pages, with placeholders and blocks only some members get, and uploaded PDF forms such as a consent form, filled in place. An appointment can ask its participants to bring such a form or to hand in a scan of the signed copy. Letters and forms leave a signature field for each signer, and each template names the member who issues its documents, whose saved signature can sign them automatically. Once a manager asks for their signatures, members and guardians are told by mail and sign online from their open tasks with a signature drawn there or kept in the account, and the station seals each signed version, mails each signer a copy and lets anyone check it on the verification page. Documents name people by their official names and guardians in their set order, and pronouns follow the new gender profile field or use the first name. Managers generate documents on the member page, in the document store or for many members at once, and members and guardians generate those marked for self service in the new Documents menu. Templates take their body from a Word or OpenDocument text, print in built-in fonts or in fonts that the instance, an association or the station uploaded, and are duplicated as the start of new ones. Stations can send their mail through the instance's providers, within a share of each provider the instance sets aside for them. A short profile opens from any member's name, a new name members give themselves waits for the member management to approve it, and private tags are seen by the member management alone. A station asks the owner before an existing account joins one of its members, and only the owner changes the address or sign-in of an account that several stations share.

### New Features

- **Letter templates for member documents.** A letter is written in blocks like the station's pages, with a header, a body and a footer in rows of up to three columns (four in the header and footer), horizontal dividing lines, vertical ones between two columns, and gaps, and placeholders for member data, guardians and the station, whose dates print in a ready-made or an own format. A block can be limited to some groups, member types or tags or to members with or without a second guardian, and pronouns follow the gender field in the letter's language.
- **Gender as a profile field type.** A gender field is a choice whose answers carry the pronouns documents use for the member in each language, or the first name instead. A station has one, its own or its association's, and an existing choice field can become one with its answers kept.
- **PDF templates fill uploaded forms.** An uploaded PDF such as a consent form gets text fields, check marks and signature fields placed on its pages, and the form fields it brings, outlined on the page, are filled from member data. A new version of the PDF keeps the fields, and documents generated before keep the version they were filled from.
- **Empty signature fields for each signer.** Letters place signature lines with a short text below, and PDF templates signature fields, for the participant, the issuer, the first or second guardian, every guardian in a field of their own, or any one guardian. The fields print as lines to sign on with the signer's name, or their role where nobody is known, below and stay empty in the file for a later signature, and for a member with a single guardian the second guardian's line and data stay out.
- **Documents are signed online.** Members and guardians sign every field waiting for them in one go from their open tasks, across documents and for each child: they read each document, tick each statement and then confirm once with a passkey, a security key, an authenticator code or, without a second factor, the password. A signed field shows the signature picture, each signing files a new version sealed by the station and checkable at `/verify`, and the record of who signed, when and how is downloaded beside it, on its own or joined to the document as a copy for handing out.
- **A signature of one's own.** Under Account → Signature a signature is drawn, typed as the name in a handwriting style, or uploaded as a photo or scan that is cut out onto a transparent background. It applies at every station and is used when signing; without one, signing asks for one to be drawn on the spot, and a child signing through a guardian's account always draws its own.
- **Letters signed for their issuer.** Where a template names its issuer and that person agreed under Account → Signature, every letter generated from it, documents to bring for appointments included, carries the issuer's signature picture in the issuer field and is sealed by the station. Without that consent or without a saved signature, the field stays empty and the letter is not sealed.
- **Signatures are asked for, reminded of and copied by mail.** Whoever a document asks to sign is notified in the app and by mail, reminded weekly up to three times while the signature is missing, and whoever asked is told of every signature. Each signer then receives a mail with the SHA-256 of the sealed version and links to it and to its record, with the PDF attached only where its template allows.
- **Templates set what signers declare.** Each signature line and signature field of a template can carry the statement its signer confirms; otherwise a default in the template's language applies, in which a guardian declares custody of the member by name. A manager asks for the signatures right after generating a document or later from Documents → Generated documents, and the template sets how many months signed documents are kept after the member leaves and whether a signer's copy carries the PDF.
- **Managers follow and settle signatures.** A document's tile and Documents → Generated documents show whether it is signed, partly signed, open, withdrawn or replaced, mark a field nobody can sign, and offer the current sealed version and each earlier one for download. Managers see every field with its signer and how it was confirmed, record a signature made on paper, waive or withdraw a field or the whole request, and ask again on a corrected document.
- **Fields the signer fills in.** Letter and PDF templates can ask a signer for details of their own, such as a phone number for emergencies, each with a label, whether it is required and how many characters it takes. The signer types them when signing, and the values are written into the document before it is sealed and listed on its signature record.
- **Timestamp services for seals.** Every seal carries a timestamp from the first public timestamp service in `signing.timestampUrls` that answers, which receives only a hash of the document, and `signing.timestamps` switches them off. A service outside the built-in list needs the root certificate it answers under in `signing.timestampRoots`, or it is never asked.
- **Timestamps of signed documents are renewed.** With `signing.archiveTimestamps` switched on, off by default, a signed document whose newest timestamp is about to run out gets a new one over the whole document as a new version, so its seals stay provable for as long as it is kept. A signed document sealed while no timestamp service answered gets its timestamp as a new version once one answers again.
- **Seal keys after a lost key file.** When `data/secrets/encryption.key` is lost, the administration lists the seal keys that no longer open, and no station seals until an administrator gives them up under Settings → Security → Seal keys, which never happens on its own. The next seal then creates new keys, and documents sealed before stay valid through the old authority's certificate, which stays published.
- **Each template names who issues it.** A template names a member of the station and their function, which fill the issuer's placeholders with the official name in every document, self service included, and the issuer's signature line belongs to that member. A manager picks another member for one document or one run, and a template without a current member as its issuer lists the issuer as missing data.
- **Documents generated for a member.** On a member's page, or in the document store with the member chosen there, a document is generated from a template after a preview that names any missing data, and filed in the member's documents. Letters are filed as PDF/A, and every document is recorded with the template version and the SHA-256 of the file, which Documents → Generated documents lists.
- **Members generate their own documents.** Templates marked for self service appear under Documents → My documents, for oneself and for each child. A document is generated once the profile holds the data it needs, and the same document again only after a waiting time of 30 days by default.
- **Documents for many members at once.** From the document store or for members chosen in the member list, a template is generated for many members in a background run, after a preview that names the missing data of each. The run goes on when the page is closed and lists the members whose document could not be filed, with the reason.
- **Documents to bring to appointments.** An appointment or an appointment template asks participants to bring documents from templates marked for appointments, which fill in the appointment's name, times and place; without registration, everybody the appointment is meant for counts as a participant. On the appointment page participants or their guardians sign each document online, download a filled copy or upload its scan, and whoever manages the registrations sees every participant per document in three groups, needing action, still missing and done, with each copy, sealed version and scan to download.
- **Signed scans of documents to bring.** On the appointment page, participants and their guardians hand in a scan of the signed copy without needing the right to upload documents, and the scan is filed in the participant's documents. While it waits for whoever manages the registrations to confirm it as signed on paper or turn it down, nobody is asked or reminded to sign that copy online; turning it down asks for the signatures again and tells the participant and their guardians the reason.
- **Documents to bring are signed at registration.** Registering for an appointment whose documents to bring have signature fields files the participant's copy, asks for its signatures and ends on a step to sign online, download the copy to read or print, hand in a scan or leave it for later; a document added later asks everyone already registered too, and one taken off withdraws what is still open. The appointment page shows each signature as signed, open, confirmed on paper or waived, and to participants and guardians the issuer's signature as one the station gives rather than one missing; a confirmed scan settles the open ones, and withdrawing the registration withdraws them.
- **Partner stations' members sign at home.** A shared appointment hands each document to bring with signature fields to its partner stations as one copy per date that names only the appointment and the station, and their members sign it at their own station: when they register, on the appointment's page where it takes no registrations, or when a document is added after they registered. Each sealed copy, a withdrawal included, goes back to the station holding the appointment, which checks the partner's seal, keeps it and lists the signers; where a partner cannot sign, its members count as signature missing and a signed paper copy can be confirmed instead.
- **Agreements of appointments without registration.** On an appointment without registration, a document to bring with signature fields is signed online from the appointment page, and signing counts as attending, so a refusal for that date is taken back. Whoever manages the registrations sees under the Attendance tab who signed and who refused afterwards.
- **Signed agreements can be withdrawn.** The member, a guardian or a signer withdraws an agreement signed online or confirmed on paper from the appointment page or from the document, with an optional reason, and whoever runs the appointment or asked for the signatures is notified. The signed version stays as evidence while a new sealed version records the withdrawal of an online signature, and on an appointment with registration the registration is flagged and the agreement is asked for again; a scan still waiting for confirmation is taken back instead.
- **Associations keep templates for their stations.** An association writes letter and PDF templates in its administration, and its stations use them next to their own without changing them. Each station decides whether and which of its members generate one for themselves and who of its members issues it, and placeholders fill from the member's own station and the association.
- **Word and OpenDocument texts fill a template.** A .docx or .odt file fills the body of a letter template as a text block, and a picture on a line of its own becomes a picture block. Gaps written in brackets for a name or a date of birth become placeholders where their words are recognised.
- **Templates are chosen by their first page.** The template list and every choice of a template show tiles with a picture of the first page and badges for the kind and the settings that are on, searched, filtered by kind and sorted by last use, name or date over all templates. A template, one of the association included, is duplicated from the list or its editor into a new template of the station with everything it holds and a stored copy of its PDF.
- **Fonts for documents.** Liberation Sans, Serif and Mono come with every installation, letters also print in Libertinus Serif, New Computer Modern and DejaVu Sans Mono, and the instance, an association and a station upload their own fonts, one TrueType or OpenType file per style whose licence allows embedding, optionally with a web version for the template editor. Every font choice shows each font with its origin and a line of sample text, the template editor shows the text of a letter and single words in the fonts they print in, and a station's own font takes the place of one of the same name from further up.
- **A short profile behind every name.** Resting the pointer on a member's name or picture, or tapping the picture on a phone, opens a small card with their picture, guardians, managed members, tags and groups. Mentions in comments open the same card.
- **A new name waits for approval.** When members change their own name, it only takes effect once someone allowed to confirm member changes approves it under Members → Changes. A declined name can carry a reason, which the member sees in the notification.
- **Tags only the member management sees.** A tag can be private: only people allowed to view members see it, and the tagged member does not. A private tag labels members but cannot choose an audience, a restriction or who has access to something.
- **Requests to link an existing account.** When a station adds a member or an association adds a person whose email address already has an account, the owner is asked after signing in and, where the installation sends email, by email, and answers under Account → Links. The member page and the association's team page show whether a request waits, was declined or ran out after 30 days, and a waiting or lapsed request can be sent again a day later.
- **Stations can send through the instance's mail providers.** An instance administrator grants a station the instance's providers on the station's page in the administration, or for many stations at once in the email configuration, with a daily limit per station where wanted. The station's mail then goes out through the instance once its own providers are spent for the day, or right away where it has none, from the instance's address under the station's name.
- **A share of each instance provider for stations.** All granted stations together use at most a set percentage of each instance provider's daily limit, 50 by default, so the rest stays free for the instance's own mail. It is set in the email configuration or with `mailing.stationShare` (`MAILING_STATIONSHARE`), and the mail log shows each provider's share, which stations used it today and a warning for a provider without a daily limit.
- **Stations see what the instance carries for them.** Station → Manage → Mailing shows whether the instance sends the station's mail and how much went out that way today. The delivery overview lists the instance's providers after the station's own.

### Improvements

- **Guardians have an order.** On the member page, the guardians of a member are put in order with the arrows or by dragging. Documents name the first one as guardian 1 and the second as guardian 2.
- **Imports read files for what they are.** Wiki and legal document imports recognise Word, OpenDocument and EPUB files by their content, also under another file name.
- **Association profile fields in templates.** Templates name the answers to the profile fields of the association, and the name and address of the association. A station's templates offer the association's fields that reach the station.
- **Media for associations.** The administration of an association has a media page for the pictures of its templates, wiki and news. Pictures a template uses are kept when unused files are cleared.
- **Template writers see the whole media library.** Whoever writes document templates sees and organises every file in the station's media, not only their own uploads.
- **Text alignment in the text editor.** Paragraphs and headings in pages, news, wiki articles and letters are aligned left, centred, right or justified from the editor's toolbar. The alignment shows on the published pages and in the letter and wiki PDFs.
- **Any colour for text and highlights.** Next to the ready-made colours, the editor's text colour and highlight take any colour as a hex code or from a colour picker. The chosen colour shows on the published pages and in the letter and wiki PDFs.
- **A font size for selected words.** The editor's toolbar sets selected words in pages, news, wiki articles and letters to a size from 6 to 96 pixels, and an empty field gives them their normal size back. The size shows on the published pages and in the letter and wiki PDFs.
- **Borrowed gear from other installations is listed.** Gear borrowed from a partner station on another installation now appears among the borrowed gear once it is handed over, and leaves the list when it is given back. Both installations need this version for it.
- **Partners keep lending with a station that moved.** When a station moves to another installation, the stations it leaves behind reach it there as a partner on another installation. Their lending requests and their lent and borrowed gear stay with them and are given back as before.
- **A reply address for station mail.** Under Station → Manage → Mailing a station names the address replies to its mail go to. It applies to every mail of the station, whichever provider carries it.
- **Station mail waits for the next day.** Once every provider of a station has used its daily limit, further station mail goes out the next day instead of being dropped.

### Security

- **Signing up for a partner's appointment on somebody's behalf.** A member could sign up, withdraw or put back another member of their station at a partner station's appointment. Now only the member themselves, their guardians and whoever runs the station's appointments can.
- **Tags held to their own station.** Whoever manages tags could put members of other stations on a tag and then read their names and addresses. A tag now only ever holds members of its own station.
- **Imports stay with the imported station.** In some cases an import of a station from another installation could attach lending requests and messages to other stations of this installation, or link a member to another person's account by name alone. An import now reaches only the imported station and its partners.
- **Imported passwords apply only to new accounts.** An import of a station could set a password on an account of this installation that had none, where the import named its email address. Passwords from an import now reach only the accounts that import creates.
- **Existing accounts join a station only with their owner's consent.** Inviting or importing a member with the email address of an existing account attached that account to the station without asking its owner. The member now stays without the account until the owner accepts the request.
- **Shared accounts keep their address and sign-in.** A station or a guardian could change the email address, sign-in name, password, second factor or passkeys of an account that also belongs to another station or an association. Only the owner changes those now, and an account a station import created is held the same way until its owner sets it up through the link sent to them or, where no email can reach them or a guardian, signs in and replaces the imported password.

### Changes

- **Documents have their own menu.** The sidebar has a Documents group with My documents, the document store, templates, generated documents and fonts, where the store, templates and fonts used to sit under Members. Old addresses and the links in earlier notifications lead to the new pages.
- **Station administrators manage document templates.** The station administrator permission now includes the new permission for document templates, which is also part of the documents permission.
- **Association administrators manage templates and fonts.** The association administrator permission includes the new association permission for document templates and fonts, which also opens the association's media.
- **One German name for trial members.** The German interface called trial members by two different names on different pages. It now uses one name everywhere, including the waiting list invitation and its email.

### Fixes

- **An ended sign-in could leave the browser stuck.** In some cases a browser whose sign-in had ended kept showing pages that only answered "Sign in first", and the sign-in page sent it straight back. It now returns to the sign-in page.
- **Escape did not close the text dialog.** In the text dialog of the page, news, wiki and template editors, the escape key did nothing while the cursor was in the text. It now closes the dialog from there too.
- **Editor panels were cut off at the edge of the field.** In some cases the colour choice, the link, image and video panels of the text editor and the menus of rows and blocks in the page editor were cut off by the edge of the text field or of a dialog. They now always open in full.
- **Several spaces in a row became one.** Several spaces typed in a row in the text editor shrank to a single space once saved, on pages, in letters and in wiki PDFs. They now stay as typed, in the editor, on the page and in print.
- **Text beside a picture started lower.** In a row of blocks on pages and in the page editor, text next to a picture began a little below the top of the picture. It now starts level with it.
- **The member list in visibility filters was cut off.** Where a visibility or access restriction offers a choice of members, the list opened only as wide as its button, so the search and the names could not be read. It now opens wide enough for the names and stays inside the window.
- **Pictures of PDFs were blurry.** The small pictures of PDFs in the media library, among member documents and among event attachments were so coarse that their text could not be read. They are now drawn finer and shown at the size of their tile.
- **New tags lost their colour and badge.** A tag created with a colour or as a badge was saved without them until it was edited. Both are now kept from the start.
- **Moving a station lost files and settings.** After a station moved to another installation, its files could show the content of another entry or none at all, and in some cases the move failed. Group permissions, access to wiki folders, restrictions and requirements by member type, saved filters, answers to registration questions, items owned by the association, lent and borrowed gear with its lending requests, results of inventory checks, gear planned for appointments and parts of the profile change history could also be missing; every file and setting now arrives with the station, and documents keep their pictures, tags and members.
- **Moved stations on their own storage showed wrong files.** When a station whose files lie on its own S3, SMB or SFTP storage moved to another installation, its files could show the content of another entry or none at all. Each file is now copied within that storage to where the moved station looks for it, and the regular storage check no longer deletes files there that one of the two installations still uses.
- **A failed import deleted the station it ran into.** When an import of another station's data into an existing station failed, the existing station was deleted with everything it held. The station now stays in place with everything it held.
- **An import into a station changed its identity.** When another station's data was imported into an existing station, the existing station took on the other one's identity, which cut it off from its own files and partners. It now keeps its own identity.
- **Moving a station skipped or doubled entries.** In some cases moving a station with many entries left some of them out and brought others twice. Every entry now arrives exactly once.
- **Deleting a member could delete an account still in use.** When a member who belonged to no other station was deleted, their account could be deleted too, although it still held a role in an association. Only the member is removed now, and the account keeps its role in the association.
- **Appointment equipment failed without inventory access.** Members allowed to edit appointments but not to read the inventory saw an error when opening an appointment's equipment, and found nothing to choose when adding a line. The inventories, kinds and pieces to choose from are now open to everyone allowed to edit the appointment.
- **A refusal taken back still counted as not coming.** On appointments without registration, a member who took back their refusal could still be marked away on the attendance sheet, left out of reminders and calendars, and counted among the refusals. Taking a refusal back now counts the member in again, including refusals taken back before this release.
- **System mail could stay unsent for good.** In some cases, once every provider of the instance had reached its daily limit, a waiting mail such as a password link was never sent, not even the next day. It now goes out the next day.

## v26.21.5

The forms list shows, for each person a form can be filled in for, whether an answer is already on file.

### Fixes

- **Guardians could not see which forms were filled in for whom.** The forms list showed one button per form, based only on the guardian's own answer, so an answer given for a member in their care did not show. Each form now has a line per person it can be filled in for, with whether that person has answered and a button to fill in or change their answer.

## v26.21.4

Email addresses are recognised regardless of capital letters when signing in and when asking for a new password.

### Fixes

- **A capitalised email address was not recognised.** In some cases, for example when a phone capitalised the first letter, signing in failed and a password reset sent no mail. Email addresses are now recognised regardless of capital letters.

## v26.21.3

Waiting list entries can be deleted from their own page, whatever their state.

### Fixes

- **Waiting list entries could not be deleted from their own page.** An entry could only be deleted from the list, and only while it was waiting or invited. The entry's own page now offers deleting it in every state, to everyone allowed to edit the waiting list.

## v26.21.2

A refusal of storage in the browser can be changed on the sign-in page. The privacy policy and the consent are asked again only when their text or the kinds of stored data change. Changed lines of the legal texts appear formatted.

### Fixes

- **Declining storage locked people out of signing in.** After declining storage once, the sign-in page showed only an error on every visit, with no way to change the choice. A button below the error now brings the choice back, and agreeing shows the sign-in form.
- **Changes to stored browser data asked everyone again.** A change to the list of data kept in the browser asked everybody to agree again, on a page that named no change. The privacy policy and the consent now ask again only when their text or the kinds of stored data change, and the page says what changed.
- **Changed legal texts showed formatting marks.** The page asking to agree to changed terms or a changed privacy policy listed the changed lines with their raw formatting marks, such as hash signs and asterisks. The lines now appear formatted like the text itself.

## v26.21.1

Point descriptions show while grading.

### Fixes

- **Point descriptions were missing while grading.** The grading sheet showed only the name of each point, even when a description was set. The description now appears below the name.

## v26.21.0

Theme colours show where they were missing. Editing a comment is safer. Email addresses of members only reach those allowed to read the member register. Members who set up their account from a link stay in their station, and the consent is asked on every way in. Exams can be planned with examiners per section, and only they grade them. Protocols nest to any depth, sections can be moved, and points can be bonus points. Protocols can be shared with partner stations one by one. Copying from partners is limited to what they share, and works with partners on other installations.

### New Features

- **Exams can be planned with examiners.** After a run is started, a planning page names the examiners of each section, several per section if needed, and an examiner of a section also examines everything under it. Once a run has examiners, only they grade it, each their own sections and those nobody was named for, protocol managers included.
- **Protocols can have bonus points.** A point can be marked as bonus in its dialog. It adds to the score when checked, but not to the maximum of its section or the protocol, and it helps reach the pass mark.

### Improvements

- **Grading names the member's next station.** After "Checked & exit", the examiner sees the next open section in the order of the sheet and who grades it there. After the last section, it starts over at the first open one.
- **Protocol sections nest to any depth.** A subsection can have subsections of its own, as deep as needed, in the editor, on the grading sheet, in the evaluation and in the PDFs. A section can be cut and pasted into another section or back to the top level, with everything under it.
- **The run page shows what is left.** Each member of a run shows every section as finished or open, and the grading sheet names the sections not finished yet. A run can be planned like the last run of the same protocol.
- **Quiz catalogs can be shared with partners.** In the catalog list, each catalog of the station can be shared with all partner stations and unshared again, and shared catalogs carry a mark. The new "Share quiz catalogs" permission, part of managing tests, allows it.
- **Protocols can be shared with partners.** In the protocol list, each protocol of the station can be shared with all partner stations and unshared again. Shared protocols carry a mark in the list, and the new "Share protocols" permission, part of managing protocols, allows it.

### Security

- **Names in comment mentions are shown as text.** When a comment was edited, the name of a mentioned member was read as part of the page rather than shown as text. It is now always shown as text.
- **Member lists no longer carry email addresses.** Pages that only let someone pick a member, such as inventory, attendance or visibility filters, received the email address of every member, and member menus showed it. These addresses now reach only those allowed to read the member register, and member menus show names only.
- **Copying from partners takes only what they share.** Copying a protocol or a wiki article from a partner station could reach content of other stations on the same installation that was never shared. A copy is now always fetched from the partner station, which hands out only what it shares.
- **Quiz catalogs open only at their own station.** The name, description and categories of another station's quiz catalog could be opened by someone allowed to view catalogs. A catalog now opens only at the station it belongs to.

### Changes

- **The consent is asked on every way in.** Setting a password or a passkey from a link asks the same consent as the sign-in form, and anyone signed in who was never asked sees it once. Every answer is a button of the same kind, and no optional storage is switched on in advance.
- **An exam finishes once every section is checked.** The "Finish exam" button is gone: marking the last open section with "Checked & next" or "Checked & exit" finishes a member's exam and stores the result. Until every section is marked, the sections of other examiners included, the exam stays open.

### Fixes

- **Field templates were asked of trial members.** Fields added from a profile field template were put to the form that was shown, which on opening was the one for trial members. Fields from a template are now created without an audience, and each is put to the right forms afterwards.
- **Some theme colours were missing.** On many pages, highlights, links, backgrounds under the mouse pointer, progress bars, error messages and success marks were shown without their colour. They now show in the theme colours.
- **A member could stay held by one tester.** When a tester left the grading sheet without closing it, nobody else could grade that member again. A hold now ends after four hours.
- **Quiz catalogs of partners could not be copied.** Copying a catalog a partner station shares was always refused. It now creates a copy with all its questions.
- **Copying from a partner on another installation failed.** A protocol or a wiki article shared by a station on another installation could be opened but not copied. Both can be copied now.
- **Groups offered members they do not accept.** The list for adding people to a group limited to member types also offered everyone else, and adding them was refused. It now offers only members of the types the group accepts.
- **The movement sheet dropped a second item of the same kind.** When a member exchanged two items of one inventory, such as two shirts, the exported sheet showed only one of them. Each such item now gets a column of its own.
- **Members who set up their account from a link could not stay in their station.** In some cases a member who set up their account from the link in their mail was sent to the overview of all stations again and again. The chosen station is now always kept, and a member with a single station is taken straight to it.

## v26.20.3

Protocols keep their place while they are being edited, and their sections and points can be sorted.

### Improvements

- **Sections and points of a protocol can be sorted.** Sections, subsections and points move up and down with arrows, or by dragging on a computer, each within their own level. A new point opens with the cursor in its name.

### Fixes

- **Protocols jumped back to the top while being edited.** After every new or changed section or entry, the protocol page scrolled back up. It now keeps its place.
- **A changed section moved to the top.** In some cases a section moved to the first place of its protocol once it was changed. Changing a section or a point now keeps its place.

## v26.20.2

The daily usage report goes out on every instance again.

### Fixes

- **Some instances never sent the daily usage report.** An instance whose report time fell within the last minutes of the day sent nothing, or skipped days. Report times now always fall early enough in the day to be sent.

## v26.20.1

Stations of other instances show their logos on the discovery page. The logos come from this instance, so a visit to the page never reaches another instance. Links to a station's public page lead only to pages that exist. Tiles on the discovery page show what each station offers publicly and look the same for stations of every instance. The page opens with a map that names every station on it. Stations of other instances can be asked to federate like stations of this instance. Requests and their answers arrive as notifications.

### Improvements

- **Station tiles show what is public.** On the discovery page, each tile has chips for an open waiting list, the wiki, the calendar and the blog, each leading straight there, and shows the station's address when it is published. Stations of other instances look the same as stations of this instance, apart from the address of their server.
- **The discovery page opens with the map.** The map sits on top of the page with every station's name on its marker, and the search below it filters the map and the list together. A click on a marker opens that station's tile right below the map, and the page address keeps the choice for sharing.
- **Federation requests reach stations of other instances.** A station of another instance can be asked to federate from the discovery page or with its pairing code, the same way as a station of this instance. Its managers accept or decline on the federation page, sent requests are listed there with their state, and after a decline the same station can ask again after 30 days.
- **Federation requests and their answers are notified.** Whoever manages a station's federation is notified of a new request, and the asking station of the answer. The notification links to the federation page and also goes out by mail where notifications by mail are switched on.

### Security

- **Discovery answers come only from the instance asked.** An answer to a discovery ping was accepted from any instance that knew the ping's one-time code, not only from the instance the ping went to. Answers from any other instance are now refused.

### Fixes

- **Stations of other instances showed no logo.** On the discovery page, stations of other instances appeared without their logo. Their logos are now kept on this instance and shown from there, even while the other instance is down.
- **Links to public pages that did not exist.** Stations listed on the discovery pages of other instances could link to a public page that did not exist. The link is now only sent when the station has a public page.

## v26.20.0

Stations, associations and the instance now follow the same rules for profile questions, storage, notifications, documents and groups. More than twenty security gaps were found and closed, from hidden appointments to profiles any signed-in member could read. Forms have pages, branching, a preview and drafts that can be continued later. The new expiry date reminds in time, and single dates of a series can be cancelled and restored. The association gets its own notifications, a storage history and documents like a station. Stations without a mail server can take in people with one-time passwords. Deleting a template or a field keeps every entry. When Ember refuses something, it now says why, in the reader's language and with a unique error code that lets developers identify it quickly. DeepSeek and Mistral were added as AI providers.

### New Features

- **Profile fields can hold an expiry date.** A profile field can hold a date that runs out, such as a first aid course or a driving licence. It turns yellow when the date is close and red once it has passed, and the member and their member management get a reminder beforehand.
- **Forms can have pages and branching.** A form can be split into pages, and each page can lead to the next one, to a later page or directly to sending. A single-answer question can choose the next page, and the results show how many people saw each question.
- **Unsent forms are kept as drafts.** A form that was started but not sent is kept and reopens on the page where it was left. Only the person filling it in and whoever looks after them can see it, and it is removed when the form closes.
- **Single dates can be cancelled and restored.** Managers can cancel only the date they have open, and cancelling a whole series remains a separate, final step. A cancelled date can be restored as long as it lies ahead, and everyone still registered is notified.
- **A page lists the server's background tasks.** A new page under Monitoring lists every job the server runs on its own, such as sending mail, reminders and clean-ups. It shows how often each one runs, when it last ran, how long that took and its last failure, counted since the last restart.
- **Groups can be combined into sets.** Groups can be put into a set, such as the levels of a training, and a member belongs to only one group of a set. Sets are managed on the groups page, and choosing another group of the set moves the member there.
- **One-time passwords for stations without mail.** A station's administration can give a member a one-time password on their member page, and in the creation wizard when there is no mail server. It is shown once for copying or printing and is valid for seven days, and the member chooses their own password at the first sign-in.
- **All accounts of the instance in one list.** Instance administrators find every account under Accounts, with its stations, associations, last sign-in and sign-in methods. Resetting the second factor, retiring a password and issuing a one-time password are done from there.
### Improvements

- **Number columns can be filtered by value.** Besides the range, the filter of a number column such as age lists the values in its rows. Each value can be ticked on its own.
- **Form preview, duplicating and a closing message.** The form editor shows the form as people will fill it in, including the path through the pages. Forms and questions can be duplicated, and a custom message and link can be shown after sending.
- **Questions and pages can be dragged.** Questions can be dragged within a page or across pages, and whole pages can be moved. Leaving the editor with unsaved questions asks first, and reopening it offers them back.
- **Lending works with partners on other instances.** Partner stations on different instances can browse, request, lend and return gear in the same way as stations on one instance. Both instances need this version, and a partner appears among the offers once it has updated.
- **Errors lead to the affected question.** When answers cannot be sent, the form opens the page with the problem. Every question that needs attention is marked.
- **Cancelled dates are marked everywhere.** The upcoming list, the month calendar and the personal calendar feed cross out a cancelled date and mark it as cancelled. Signing up for it is no longer offered.
- **SFTP and SMB storage handle requests in parallel.** Pages with many pictures no longer load one file after another, and stations on the same cluster storage share their connections. In a test, 32 reads during a large upload took half a second instead of four, and the storage page of the help center describes the limits.
- **Unreachable storage gives a clear message.** When a station's storage does not answer, readers are told that it cannot be reached at the moment. They get `503 Service Unavailable` instead of a general error.
- **Pictures take less space and load faster.** The smaller sizes of avatars, logos and wiki, quiz and lost and found pictures are stored as WebP. Sizes as large as the original are no longer kept, and pictures uploaded earlier stay as they are.
- **Announcing an appointment prepares the entry.** "Announce as news" opens an entry with an event block for the chosen day and the appointment's description. A short text covers what the block does not show, such as the deadline and the number of places, and every part can still be changed.
- **News entries can show event blocks.** A news entry or wiki article can show an appointment as an event block, including a chosen day of a repeating one. Readers outside the station, such as partner stations or the public blog, see a short note for internal appointments instead.
- **Attendance templates can include member types.** A template can name member types as well as groups, and everyone of a chosen type is put on its sheets. A sheet started from a template has its types and groups preselected, and they can be kept or changed for that sheet.
- **Discovery lists stations of other instances.** The public discovery page at `/discovery` also shows the public stations of the other Ember instances this one knows, each marked with its instance and linked to its public page there. A search field finds stations on every instance by name, place, association or instance.
- **Station setup explains the discovery listing.** The visibility step of a new station's setup explains each choice, including listing on this instance only. It shows which details a public listing shares, and saving the preset choice unchanged completes the step.
- **Groups can be limited to member types.** A group can be limited to some member types, such as team and manager, and accepts nobody else. When a member's type changes, they leave the groups that no longer fit, and their edit page lists those groups beforehand.
- **Groups and tags appear above permissions.** On a member's edit page, groups and tags are shown as compact chips above the permission list, and the groups of a set are a single choice. Groups meant for other member types are greyed out and show the types they accept.
- **Edited news comments are marked.** A news comment changed by its author is marked as edited. Comments on appointments, wiki files and board tickets were already marked.
- **Comment notices are consistent everywhere.** A notice quoting a long comment on a news entry or wiki file ends its excerpt with "…", as for appointments and board tickets. When someone is mentioned in a ticket comment, the notice names the author instead of the ticket.
- **Exports show answers the same way.** The member list, registration table, attendance sheet, appointment list and member inventory lists show yes and no as words in the station's language. Dates appear as days and members by name, where some exports used to print raw values such as "true" or a member's number.
- **Field types have the same names everywhere.** Every screen where a station sets up its own fields, from profile questions to waiting lists, offers the types under the same names. Answers look the same everywhere as well, including attendance sheets, board tickets and the public waiting list status page.
- **Board fields can be required.** A board field can be marked as required, so its value can be changed but not cleared. Choice field answers are entered one per line, as everywhere else.
- **Appointment templates include registration questions.** The appointment template editor sets up the questions asked at registration. It is the same editor an appointment uses.
- **Gear number fields accept steps below one.** In the field editor, a gear number field's step can be set to a fraction such as 0.5. The field then accepts decimal numbers.
- **Configuration help lists every setting.** The help center's list of settings and environment variables comes directly from the server. It also covers the device sign-in limits, the older mail fallbacks and the encrypted storage credentials, each with key, variable and default.
- **Association notifications appear in the app.** Association → Notifications lists the association's notices, and opening one leads to its page and marks it as read. The bell in the association's menu counts unread notices, and reminders held back while an earlier one was unread are sent again once that one is read there.
- **Refusals show the value concerned.** When something is refused, the message shows the value it concerns, in the reader's language. This can be how much association storage is left, how many items are still limited to a group or which question an answer did not fit.
- **Movement chains can confirm receipt automatically.** Each chain on the movement chains page has a switch that confirms receipt for the member as soon as a piece arrives. The movement's history marks that step as confirmed automatically, and other chains still ask.
- **Association storage has a history.** The association's storage screen lists every change: the storage that was set, each decision, each move and each refused change. A move started for a station also appears in that station's history.
- **Every storage screen asks before files move.** Moving a station's files or giving up the association's storage asks for one confirmation, as the station and instance screens already did. All three screens show the same summary card and the same question.
- **Refused storage changes are recorded.** When a storage change is refused, the history of the station, the association or the instance records it with the reason that was shown.
- **Documents of people who left can be cleared.** A new switch on the documents page shows only documents about people who have all left, been archived or been deleted. Some of them, or all that the filter finds, can be selected and deleted together after one confirmation.
- **The association shows documents like the station.** On a person's page in the association, documents are tiles that can be opened and previewed, as at the station. A document filed there names the person who filed it.
- **DeepSeek and Mistral can write quiz questions.** DeepSeek and Mistral can be chosen as the AI provider for generating questions and wrong answers. Personal keys and the station's key work as with the other providers.

### Security

- **Entries for named people are limited to them.** A form, appointment, blog entry or quiz meant for a list of named members was shown to the whole station. Only the people named and those who manage the entry can see it now.
- **Hidden appointments can no longer be opened directly.** A member could open a hidden appointment's details, registrations and comments by requesting its number directly, and registration counts included hidden appointments. Ember now answers such requests as if the appointment did not exist, unless the member may see or edit it.
- **Same-instance partners see only shared content.** A partner station on the same instance could open quizzes, test protocols and wiki articles, and read and write comments, that were never shared with it. It now sees the same as a partner on another instance.
- **Partner edits are limited to the shared board.** A partner allowed to edit one shared board could change checklist items, move tickets and attach labels on other boards of the same instance. Its changes are now limited to the board shared with it.
- **Notices about restricted entries reach only their audience.** In some cases the notice about a new form, appointment or blog entry went to members outside its audience and showed its title. It now only reaches members who may open the entry.
- **Adding to a group requires its permissions.** Someone who could manage groups could add anyone, themselves included, to a group with permissions they did not hold. This now requires every permission the group grants, plus a fresh confirmation if it grants any.
- **Groups only accept members of their station.** A group's member list accepted people from other stations when they were sent to the server directly. Ember now refuses them.
- **Registration codes are limited to their station.** An instance administrator working in one station could open, delete or change the groups of another station's registration codes by their number. A code can now only be reached from its own station.
- **Instance drafts are visible to instance administrators only.** A station's news managers saw the instance's draft news in their list before it was published. Drafts are now only visible to the instance administrators until they are published.
- **Station applications require the confirmation mail.** Applying for a new station returned the code that confirms the applicant's address, so the address could be confirmed without the mail. The code is now only sent in that mail.
- **News managers can only remove their station's comments.** A news manager could remove a comment on another station's news entry by its number. A comment can now only be removed from its own station, which for instance-wide news is the station its author wrote from.
- **Station files are limited to station members.** Anyone signed in on the instance could open a station's media files, pictures and documents, list its media and see its cluster by naming the station. Only members of the station get an answer now.
- **Authenticator setup codes work only once.** The code entered to confirm a new authenticator app was still accepted by the next sign-in or confirmation within its short validity window. It now counts as used as soon as the app is set up.
- **Templates of other stations cannot be copied.** Someone allowed to create appointments could copy the registration questions of another station's template by giving its number. Only the station's own templates are used now, and naming another creates no appointment.
- **Procedure steps are limited to their procedure.** Someone working on one procedure could tick off, edit, delete or annotate a step of any other procedure, even in another station, and the same applied to procedure templates. A step can now only be reached through the procedure or template it belongs to.
- **Only procedure runners can write step notes.** Any member of the station could write or replace the note on a step of any procedure by sending it to the server directly. Only those who run procedures can do this now, as the procedure page already indicated.
- **Profile answers are limited to permitted people.** Any member of the station could read and overwrite other members' profile answers by sending the request to the server directly. Only the member, their guardian and those who may read or edit members can do this now.
- **Association questions respect their locks.** A station could answer its association's profile questions past their locks, including ones hidden from the station or not asked of that member. The association's member management could also answer questions of any station, and every answer now passes the same locks as the station's own.
- **Removing a group no longer exposes content.** An appointment, template, news entry, form, quiz or wiki entry limited only to a group became visible to the whole station once that group was removed or turned into a tag. Both are now only possible once nothing is limited to the group any more.
- **Instance storage is checked like a station's.** Saving it now refuses incomplete credentials and addresses the instance may not reach. An instance whose files are on a server in its own network needs `federation.allowPrivateHosts` set before switching.
- **Hidden station papers need member document rights.** A hidden document that names nobody could be opened by anyone allowed to read the station's own papers, as long as they knew its number. Only those who may read member documents can open it now.
- **Tags and retention are limited to document managers.** A member allowed only to add documents for themselves could add tags to the station's list and mark a document to be kept beyond the membership. Both are now limited to the people who manage documents.
- **File types are checked by content.** A document could claim to be a picture or a PDF while being something else, and was shown as one. Its contents now decide the type, and a file whose name says otherwise is refused.
- **Removing a group requires its permissions.** Anyone allowed to manage groups could delete a group, or turn it into a tag, and so remove permissions they did not hold themselves from everyone in it. This now requires every permission the group grants, and a fresh confirmation if it grants any.

### Changes

- **Question settings moved into a menu.** All settings except "required" are in the menu in the corner of each question. Changed settings appear as labels under its title, and one button at the end of each page adds a new question.
- **Sending a form shows a confirmation.** After a station form is sent, a screen confirms that it arrived. It leads back to the forms and, where allowed, to changing the answer.
- **The Jugendflamme template offers "None".** The quick template adds one choice field with "None" and the three levels, so every member has exactly one level. The date the level was reached is included as before.
- **Minimum registrations count days before each date.** An appointment with a minimum number of registrations sets how many days before each date it must be reached, instead of one fixed day. One-time appointments keep their deadline, but on repeating ones the old deadline is removed and must be set again in the editor.
- **The backend gets thirty seconds to shut down.** The shipped compose files and the installer give the backend container a `stop_grace_period` of 30 seconds to finish running requests and save buffered statistics and log lines. Custom compose files need the same setting on the backend.
- **Association mail is off by default.** The association's notification mail only reaches people who turn it on under Association → Notifications, where it starts switched off. Until then, its notifications only appear in the app.
- **New stations are listed publicly.** A station founded from now on appears on the public discovery page and at other Ember instances from the start. It can turn this off during setup or under Federation → Settings, and existing, imported and transferred stations keep their setting.
- **A new installation asks for its first station.** A new instance no longer creates a station called "default". After the first sign-in, the administrator names and founds the first station, becomes its manager and is taken to its setup, while existing instances keep their stations.
- **Comments are grouped in the data export.** In a personal data export, all of a person's comments are in one section, whether on appointments, news entries, wiki files or board tickets. Each one states what it was written on, and notifications pointing at a comment still open it.
- **Only authors can change board comments.** A ticket comment can be changed only by its author and removed only by its author or a board manager, no longer by anyone who could edit the ticket. Empty comments can no longer be saved.
- **Notices on watched tickets name the author.** A notice about a new comment on a watched ticket names who wrote it, in the reader's language. It follows the setting for comment notices instead of ticket updates, and nobody is notified about their own comment any more.
- **Number fields accept whole numbers only.** Number fields on attendance sheets, waiting lists, gear and board tickets accept whole numbers, as their input boxes already indicated. A gear field with a step below one still accepts fractions, and numbers saved earlier stay as they are.
- **Member fields enforce their limits.** A member field on an attendance sheet or appointment that is limited to a group, member type or tag refuses anyone outside it. This applies when the sheet, appointment or template is saved and when a registration question is answered, and members already in the field stay.
### Fixes

- **New members could not sign in without mail.** On an instance without mail, a new member never received their setup link, and the creation screen asked for a link to be passed on that no screen showed. The station's administration can now give them a one-time password instead.
- **Late declines appear on open attendance sheets.** A member who declined or gave back their place after the sheet was opened still appeared on it as undecided until someone synced it. They now appear as declined immediately, while entries marked by hand and closed sheets stay as they are.
- **Saving the same storage again deleted files.** Applying the storage that was already in use, for example to change only the password, deleted the files stored there. Ember now recognises the same location and keeps the files.
- **Headings no longer appear as member list columns.** Headings and spacers of the profile form appeared as empty columns in the member list and its export. They are now left out.
- **Comments on partner boards can be edited.** Authors could not change or remove their own comments on a board shared by a partner station. This works now, and boards shared across two instances are paused until both run this version.
- **Comment delete buttons show for the right people.** News and wiki managers did not get the button to remove other people's comments, while appointment managers saw it where removing then failed. It now shows for the author and for whoever manages that kind of content.
- **Addresses in group and tag lists line up.** In the member lists of groups and tags, the address of someone with a profile picture appeared beside the picture instead of under the name. It now appears under the name for everyone.
- **Reordering options no longer changes answers.** Reordering or renaming the options of a question with answers could change what those answers said. Answers now stay with the option that was chosen, and removing a chosen option asks first.
- **Optional questions no longer block sending.** In some cases a form was refused when an optional choice or rating question was left empty. The same happened to a choice answered only with free text, and both are now accepted.
- **Shuffling questions and options works.** The shuffle settings for questions and options were saved but ignored when the form was filled in. They now take effect, with questions shuffled within each page.
- **Exported answers show the option text.** The spreadsheet and PDF of a form's answers showed each answer in its stored form. They now show the text of the chosen options.
- **Group questions appear on every profile.** In some cases a question a station asks one group was missing from a member's profile when the association also asks questions. Such questions now always appear and can be answered.
- **Members who withdrew can be added again.** After someone withdrew or declined, the list for adding members to an appointment no longer offered them. Managers can now add them again.
- **Members who withdrew can sign up again anywhere.** In some cases a member who gave back their place still appeared as withdrawn and could not sign up again. Signing up again now works from both the upcoming list and the appointment's page.
- **Repeating appointments keep their dates apart.** On a repeating appointment, the registrations tab could show answers, lists and counts from a different date than the one open, and signing off could give up the place on that other date. The tab now stays on the opened date.
- **Event block buttons on pages work.** The button of an event block on a station page led to a page that does not exist. It now opens the station's public calendar.
- **Event blocks on pages keep their appointment.** Saving a station page could drop the appointment chosen in an event block, which then showed as no longer available. The blocks now keep the selected appointment.
- **The profile field list fits medium screens.** Between phone and wide desktop sizes, the profile field list compressed its names until the rows overlapped. It now switches to tiles as soon as the table no longer fits.
- **Sign-up is only offered where allowed.** A member could be offered sign-up for an appointment meant for part of the station, and only learned it was closed after pressing the button. Now only those who may register see the button, and everyone else sees a short note explaining why.
- **Repeating appointments show their actual interval.** The page of a monthly, quarterly or yearly appointment called it weekly. It now shows the actual interval, as the list of appointments does.
- **Cancelling one date no longer cancels the series.** Cancelling a repeating appointment, by hand or for too few registrations, cancelled every date and notified everyone registered for any of them. Now only the date concerned is cancelled, and the automatic check counts only that date's registrations.
- **The public calendar marks cancelled appointments.** The station's public page and public calendar feed listed cancelled appointments as if they were still taking place. They now show them as cancelled.
- **Statistics no longer drop after a restart.** Each restart lost up to an hour of page visits, plus the latest traffic counts, request timings and log lines. They are now saved before the server stops, as long as it gets its time to shut down.
- **WebP pictures can be uploaded everywhere.** Uploading a WebP picture as a station logo or as a wiki folder icon or image failed, and sometimes removed the existing picture. WebP is now accepted like any other format.
- **Instance storage works after a station moves back.** When a station with its own storage moved back to the instance storage, every instance file on SFTP, SMB or S3 could fail until Ember was restarted. The instance storage now stays available.
- **Attendance sheets keep their chosen people.** A sheet started for chosen member types and groups still listed the template's groups, and filling it from its appointment added their members. A sheet now keeps its people on screen, when it is filled again and in its PDF.
- **The attendance report uses proper type names.** The report heading and its preview showed member types as "TEAM" or "GUARDIAN". It now uses the same names as the rest of the page.
- **SMB storage recovers from a dropped connection.** In some cases, once the connection to an SMB server was lost, every file on it failed until Ember was restarted. Ember now signs in again on the new connection.
- **Changed storage settings close old connections.** Every change to a station's or a cluster's storage left the connection to the old server open until Ember was restarted. Replaced connections are now closed.
- **Deleting on SFTP storage no longer fails.** In some cases removing a file that was already gone from SFTP storage returned an error. It now succeeds without an error, as on every other storage.
- **Animated logos showed only one frame.** An animated GIF uploaded as a station logo, and a GIF's tile in the wiki, showed only the first frame. They are now animated.
- **The page at `/pitch` fits phones on load.** In some cases the attendance buttons in its example kept their desktop width on a phone until the screen was rotated or resized. The page now switches to the phone layout as soon as it loads.
- **An unreadable message no longer stops imports.** In some cases a single message that the mail server could not deliver made the import fail every time, until the mailbox was suspended. Ember now skips that message and imports the rest.
- **Removed pages say that they are gone.** Opening a public page, wiki article or shared link that was no longer available showed an error without explanation. The page now says that it is gone, and the link dialog shows a warning while the station's public pages are switched off.
- **News blocks keep their news entry.** Saving a page or article dropped the entry chosen in a news block. The block now keeps it and shows its current version, and its search only offers entries every reader may see.
- **Sharing a board with partners saves again.** Saving which partner stations see a board failed, so no board could be shared. It saves now, and for each partner a member type there can be chosen that may see it.
- **Association mail uses the right language and time.** The association's notification mail was always in English, and its send times were read in UTC instead of local time. It now uses the language and time zone of the association's home station.
- **Notifications no longer arrive twice.** In some cases the same notification appeared twice when two people did the same thing at the same moment. It now appears once.
- **Former guardians are no longer notified.** People who had left a station could still get notifications and mails about the members they used to look after. They no longer receive them.
- **Quizzes from partners on other instances open.** A quiz shared by a partner station on another instance could not be opened once it contained questions. It now opens with all of them.
- **Shares reach named partners on the same instance.** A news entry or appointment shared with named partner stations never reached a named partner on the same instance. It now reaches every partner it names.
- **Comments on partner content across instances work.** Authors could not delete their own comments on a news entry or appointment of a partner on another instance. Sometimes a new comment could not be added to such an appointment either, and both now work.
- **Own boards no longer appear among a partner's.** In some cases a board a station shared with a partner on the same instance appeared in its own list of that partner's boards. The list now shows only what the partner shares.
- **Partner tickets on other instances can be unwatched.** A member watching a ticket on a board shared by a partner on another instance could not stop watching it. This works now.
- **Network map links open the right station.** On the map of the discovery network, the link to a station on another instance opened a page that did not exist. Once both instances run this version, it opens the station's public page.
- **The footer links to discovery on phones.** On narrow screens the footer did not show its link to the station directory. It now shows at every width.
- **Changing a member's groups works reliably.** Choosing groups on a member's edit page failed for people who could edit members but not manage groups. Two people changing one group at the same time could also undo each other's changes, so the page now saves only that member's groups.
- **Sharing with chosen partner stations works.** Saving an appointment or news entry shared with only some partner stations was refused. It now saves with the chosen partners.
- **Editing an appointment keeps questions public.** Saving an appointment turned off the public setting of each of its questions, so they disappeared from the public calendar. Questions now keep their setting.
- **Attendance fields without a default show correctly.** The template editor showed an attendance field without a default as if it had one, and saving stored an empty text, a zero or a no. The editor now shows such fields without a default.
- **The registrations overview shows the limit.** The overview of registrations did not show how many places an appointment has. The limit is now shown beside the appointment.
- **Restricted news entries show their lock.** A news entry meant for only part of the station appeared without the lock that marks it. The lock now shows in the news list and on the entry.
- **New appointment categories keep all their settings.** A new category was saved without its limit of shown appointments and without its public setting, so both had to be set again. Both are now saved with the category.
- **Editing a category keeps its position.** Saving an appointment category moved it to the top of the list. It now stays where it was.
- **Restricted forms show their lock.** In the list of forms to answer, a form meant for only part of the station appeared without its lock. The lock now shows.
- **Saved member list filters are kept.** Saving the current member list filters under a name ended in an error, so nothing was saved. The filter now saves and is offered again like any other.
- **Procedure template steps can depend on each other.** Adding or removing a dependency between two template steps was refused, so no template could have one. Dependencies now save, and each step shows what it waits for.
- **Procedure template steps keep their order.** Steps added or edited in a procedure template were all placed at the top, so the order could shift after every edit. A new step now goes to the end, and an edited one keeps its place.
- **Clearing a step note removes it.** Emptying the note on a procedure step kept the old note. Clearing it now removes it.
- **AI quiz questions arrive complete.** Asking the AI for new catalog questions, or a new version of selected ones, failed, and questions that did arrive had no answers. Generated questions now arrive and are saved complete.
- **Free-text and picture questions show answers.** In a quiz catalog opened read-only, free-text and picture questions showed no correct answer. They now list the accepted answers like every other kind.
- **Corrections are marked in a piece's history.** When a check corrected who holds a piece, its history showed that as an ordinary hand-back. Such entries are now marked as a correction.
- **Ember names the kind that blocks a change.** When a collection could not become a stock because kinds are still defined in it, the reason appeared as unreadable text. It now names the kind that prevents the change.
- **The association's inventory switch shows its state.** The setting that an association keeps its gear in Ember always appeared switched off when its inventory settings were opened. It now shows the actual setting.
- **Refused unsigned mail shows its reason.** In the import log of a mailbox that only files signed mail, a message refused for a missing, unrelated or broken signature appeared as unreadable text. It now shows the reason.
- **A station's public web address can be removed.** Emptying the public page's web address in the federation settings kept the old one, and it reappeared on reload. An empty field now removes it.
- **Bookmarks on federated boards show immediately.** Bookmarking a board on the federated boards page left it unmarked until reload, and a second click tried to bookmark it again. The bookmark now shows immediately, and a second click removes it.
- **Guardians see gear as the member does.** Under My inventory, the gear of members in their care showed no exchange step or picture, and still offered an exchange or loss report for pieces in transit. It now appears exactly as the member sees it.
- **Profile answers are saved to the right question.** When a station and its association each asked a question under the same number, a member's own profile page could show one answer for both. It saved that answer only to the station's question, and each question now keeps its own.
- **Accounts without an address no longer show "(null)".** An account that signs in with a username and has no email address appeared as its name plus "(null)" in the administration's account picker and second-factor reset. It now shows only the name.
- **Help examples show every granted permission.** In the help center's examples for member, user type and group permissions, the attendance and appointment management rights appeared as not granted. The examples now show them as granted.
- **The member list marks incomplete profiles.** Members who left a required profile question unanswered looked like everyone else in the member list. They now have "Incomplete" beside their name, judged the same way as the reminder on their own profile.
- **Former members no longer cause list errors.** In some cases a former member whose account was removed made reports, exports, inventory checks, a guardian's member list or a profile's history fail. Such a member is now shown by name or number.
- **"Open in browser" in feeds has a target.** In some cases a notification in the RSS or Atom feed had an "Open in browser" button without a destination. It now opens the same page as the entry.
- **Template registration questions are carried over.** An appointment created from a template did not take the template's registration questions, and sometimes took another template's instead. It now takes its own template's questions, and they appear in the editor before saving.
- **A repeated Sweego report is counted once.** In some cases, when Sweego sent the same bounce report again, the mail was sent twice or moved to the next provider too early. A repeated report is now recognised and counted once.
- **Association profile answers are validated.** An answer to an association's profile question was saved regardless of its content, such as a choice the question does not offer or an invalid date. It is now checked like answers to the station's own questions.
- **Member import skips answers that do not fit.** Importing members stored cells such as an unknown choice, an invalid date or "maybe" under a yes or no question as written. Such a cell is now left out, and the preview and result name its row.
- **Board fields refuse invalid values.** A custom field on a board ticket could be saved with an invalid date or a choice the field does not offer. Such values are now refused on save.
- **Attendance date fields can start today.** Saving an attendance template field set to start at today's date was refused with a message that it expects a date. It saves again, and new sheets start on the day they are created.
- **Leaving a limited field always works.** A member who had added themselves to an appointment field limited to a group, member type or tag was refused when leaving it after no longer belonging. Members can now always remove themselves.
- **Yes answers show as yes.** In some cases a yes saved by an older version appeared as no in an appointment's fields and in registration answers. Such answers now show as yes everywhere.
- **Board number fields can hold zero.** Entering 0 into a ticket's number field emptied the field. Zero is now kept.
- **Registration answers respect the question's limits.** In some cases the box for a number question accepted numbers outside its range, and a member question limited to a group or tag offered every member, so saving failed. The box now keeps to the range and offers only the members the question accepts.
- **Association gear opens at the station.** A piece that the association lists in its own store and sent to a station appeared in the station's lists and scanner, but opening it said it was not found. The station can now open, hand out and report it like any other piece it holds.
- **Simultaneous movement chain choices both save.** In some cases, when an inventory's chain was chosen from two places at the same moment, one save failed with an error that the entry already existed. Both saves now succeed, and the last one applies.
- **A member's gear matches the movement list.** A piece with a running exchange or return showed the step still awaited, so a jacket appeared as taken back while the member still had it, and a pending replacement showed nothing. Each piece now shows the last step that happened and whose turn it is, as in the movement list.
- **The quick check shows the last completed step.** During an inventory check, a piece with a running exchange or return showed the step still awaited, so a jacket in hand appeared as taken back and a pending replacement offered a swap that then failed. The quick check now shows the last step that happened and whose turn it is, as in the movement list.
- **Association storage tests keep network details private.** A failed test on the association's storage screen showed the exact reason, such as a refused connection or a timeout, which reveals too much about the network behind the address. It now gives the same general answer as a station's test and keeps the details in the instance log.
- **Deleted members' documents became station papers.** When a member or their account was deleted, their documents remained without a name, open to everyone who may read the station's own papers. The rest is now deleted with the member, and documents kept for the record keep their name.
- **Uploads ignored the station's limits.** Documents uploaded by hand or from the association, and files attached to a loss report, bypassed the station's size limit for one file and its storage space. Both limits now apply, as for documents that arrive by mail.
- **Switching documents off left the files reachable.** A station with the document store switched off still served each document and its picture to anyone who knew its address. They are no longer served once the store is off, and this also applies to the association.
- **Archiving from the association is complete.** A member archived from the association's member management kept their login, roles, guardians, groups, tags, documents and profile answers. Archiving there now does the same as at the station, and is refused in the same cases, such as gear still handed out.
- **Association mail links open the right page.** The button in the association's notification mail opened a page that does not exist, and most notices in it opened a station's start page instead of the association page they were about. They now open the association's own pages, in the association the mail is about.
- **Some notices did not open their page.** Opening a notice about a lending request, a storage warning or imported mail waiting to be filed did nothing in the app, and opened the start page from a mail or a feed. They now open the lending request, the storage page and the member documents.
- **Notification settings could stop saving.** Once the switch for exchange requests on the notification settings page had been changed, every later change on that page failed to save. The switch is removed, since those notices became movement notices long ago, and the page saves again.
- **Station and association answers were mixed up.** Where a station question and an association question shared a number, some profile screens showed one answer under the other and saved it to the wrong question. Every profile screen now keeps the two apart.
- **Association managers without a station can save profiles.** Association managers who belonged to none of its stations could not save a member's profile. It saves now, and the change history names the manager.
- **Field managers could not open the association's questions.** People who may edit the association's profile questions but not read its members could not open the list of questions. It opens for them now.
- **Spacers can be added to association questions.** Adding a spacer required a name that the form did not show. Spacers are now numbered automatically, as at the station.
- **Archiving kept a member's answers to the association.** When a member was archived, their answers to the association's questions were kept, even where a question was not marked to be kept. They are now cleared like the station's own.
- **New station questions keep "Keep when archived".** Creating a question with this box ticked saved it without the setting. The setting is now saved from the start.
- **Members are notified of association profile changes.** The association could fill in a member's profile from its member screen without the member being told. The member now gets a notification when it does.
- **New association storage credentials could be ignored.** In some cases, after only the password of the association's storage was changed, files were still written with the old one until Ember was restarted. The new credentials now apply immediately.
- **Old association storage settings were never deleted.** When an association pointed its storage somewhere new or gave it up, the old settings and their credentials were kept indefinitely. They are now deleted as soon as no station's files are on them.
- **A failed save could remove association storage.** In rare cases a save that failed halfway left the association without any storage of its own. The previous storage now stays until the new one is saved.
- **A refused move was listed as started.** When an association moved a station whose files were already in place, the station's history still listed the move as started. Only moves that actually start are listed now.
- **Association group changes could be partly saved.** When one part of a change to an association's member group was refused, the parts before it stayed saved, such as a new name with the old members. A change is now saved completely or not at all.
- **Deleting an association group notified nobody.** People in an association's member group lost what it granted without notice when the group was deleted. They now get the same notice as when they are removed from a group.
- **Association groups showed controls that always failed.** People who may only view the association's member groups were still offered creating, deleting and changing members, which the server then refused. Only the association's administrators see those controls now.
- **Duplicate group names caused a general error.** A station's group names kept stray spaces, and a second group with a name already in use failed without a reason. Names are now trimmed, and a name that is taken is refused with a clear message, regardless of capitalisation.
- **The storage history updates immediately.** A failed storage change, or a test of the saved storage, was missing from the history on the storage screen until the page was reloaded. Both now appear immediately, and the entered values stay in the form.
- **Association member pages showed no name.** The page of a person in the association had only "Member" as its title. It now shows the person's name.
- **Deleting a template or field keeps the sheets.** Deleting an attendance template deleted every attendance sheet made from it, and removing a single field removed its answers from every sheet. Both are now archived instead, so the sheets keep their attendance and answers and still count in reports and hours.
- **Some PDFs were missing the station's logo.** In some cases, attendance sheets and reports, the appointment list, inventory lists, test protocols and the member list were created without the station's logo, and the station setup asked for a logo that had already been uploaded. All of them include the logo again.
- **Waiting list mails were only sent in German.** Families on the waiting list of a station set to English still received their confirmation, reminders and warnings in German. These mails now use the station's language.

## v26.19.5

### New Features

- **The installer can keep Ember up to date.** On request it sets up a cron job that pulls the newest version every hour, restarts Ember with it and removes the image it replaced, and the install page offers the same as a switch. The hosting help page shows the line for setting it up by hand.

### Security

- **Daily figures no longer reveal which instance sent them.** The counts reported to a beacon were signed with the instance's key, so a beacon could tell which instance they came from. They are now sent unsigned, as the beacon settings always promised.

### Fixes

- **Search could miss words after a database upgrade.** In some cases, after PostgreSQL moved to a new major version, searches in the wiki, documents and boards no longer found words such as those written with "ae", "oe" or "ue". Ember now builds its search indexes again on the first start after such an upgrade.
- **Editing a form keeps its answers.** In some cases saving a form that already had answers deleted them. Saving now only removes the answers to questions that were removed, and asks first when there are any.
- **Changed dates in the change history were hard to read.** When a date in a member's profile changed, the member's page and the list of changes showed both dates the way they are stored, such as 2026-03-31. They are now written as 31.03.2026, the way the profile shows them.
- **Team members and managers were offered guardians instead of the members in their care.** Their relations tab, on the member's page and when editing them, was named after guardians and offered to assign one, which cannot be done for them. It now shows the members they look after, as it does for guardians.
- **Filling in a form again could replace the earlier answer.** Filling in a form for a member in your care always started empty, and sending a form a second time, for them or in some cases for yourself, could replace the answer already given, even on a form whose answers cannot be changed. The earlier answer now opens for editing where the form allows it, and is kept where it does not.
- **Hiding the age of a date of birth could not be saved.** Switching off the age shown next to a date of birth field made saving the field fail. The setting is now saved and respected.
- **Quick templates for profile fields could not be added.** Most of the quick templates in the member field settings, such as the address or the date of birth, failed to add their fields. They now add them, with the right fields marked as required or as editable by the member management only.

## v26.19.4

### Improvements

- **Appointments over several days show both ends in every list.** The Appointments page and the list for managing appointments write such an appointment from its first day and time to its last day and time, so it no longer reads as running from eight to four on every day.

### Fixes

- **An appointment over several days seemed to end on its first day.** Its own page showed the end on the day it starts. It now shows the day it actually ends.

## v26.19.3

### Improvements

- **An exchange shows both sizes in the movements list.** A row swapping one size for another shows the size handed in and the size asked for side by side, with an arrow between, so what is being exchanged reads at a glance.
- **Choosing the replacement piece points at the right size.** The size asked for stands above the piece being picked or written down, and pieces on the shelf in that size are highlighted and offered first.

### Changes

- **Answering per date is offered only on repeating appointments.** The switch to answer a question separately for each date no longer shows on an appointment that happens once, where there is only one date to answer for.
- **Managing appointments no longer lists today's appointments on top.** Today's appointments, and taking attendance for them, are on the Appointments page that opens from the sidebar.

### Fixes

- **An attendance sheet made from an appointment marked everybody who had accepted as present.** Accepting beforehand counted as having come, so the check had nothing left to check. Those rows are now left open to be marked.
- **Forms and tests that must be answered were demanded from everybody.** A form or test limited to certain groups still asked every member of the station to fill it in. Now only the people it is meant for are asked, and guardians are asked for the members in their care.
- **A mention added while editing a comment notified nobody.** Only mentions in a comment as first posted reached anybody, so a name added a moment later went unnoticed. Mentions added by an edit now notify, while those already there are not repeated.

## v26.19.2

### Improvements

- **When something goes wrong, it says what.** Instead of "that did not work", a failure now names what happened, whether it is yours to put right or ours, and what to do next. Where it looks like a fault in Ember, the same message offers to report it, and the report reaches the people who run your installation with everything they need to find it.
- **A failure that turns out to be a rule no longer asks you to report a bug.** Something you may not do, a name already taken, a file too large: each says so plainly and offers no report, so the reports that do arrive are the ones worth reading.
- **An action that worked is no longer reported as one that failed.** Saving, deleting, inviting and handing over used to say they had failed when only the list behind them would not refresh, and many people did the thing a second time. The two are now told apart, and a screen that is merely out of date says so.
- **Every failure carries a short code.** A message that says something went wrong now also shows a code such as F-021, short enough to read out over the telephone and included in the report, so whoever looks into it is pointed at the one place it came from instead of at a description of what you were doing.
- **Failure messages are in German.** The sentence naming what went wrong used to reach you in English wherever it came from the server itself. It is now written in German throughout, and any message not yet translated still shows rather than being swallowed.

- **Appointments that have happened have a tab of their own.** Both appointment lists now separate what is coming from what is done, so a station that has been running for years no longer reads years of finished appointments to find next week's. A repeating appointment stays with the coming ones as long as it still comes round, shown against the date it next falls on.
- **The appointment lists can be searched, narrowed to a stretch of dates and paged.** Every list on both pages takes a search, a category and a from and to, loads in pages instead of all at once, and keeps what you chose in the address, so the list you are looking at can be bookmarked or passed on.
- **The planner reads by date.** Appointments that happen once stand in one list in the order they fall, each showing its category, and repeating appointments have a block of their own. Picking a category is now a filter rather than a heading to scroll to.
- **A closed survey can be opened again.** The menu on a closed survey now offers to reopen it, so a survey asked last season can be asked again without being written a second time.
- **A survey's answers can be thrown away.** The menu offers to clear every answer a survey has collected, leaving the survey and its questions standing. A trial run or a round that went to the wrong people can be cleared and asked again, and whoever answered before may answer again.
- **A survey that has run out says when it did.** Its tile in the station's list carries the date it stopped, and the page somebody opens the link to says it has taken no answers since that date instead of only that it is shut.
- **A survey's settings are kept as they are changed.** Its name, its dates, its reach and its switches are saved the moment you change them, so a survey left reaching further than intended is no longer one forgotten press away. The questions still wait for Save, and the page says so.

### Security

- **Signing in gives nothing away about who has an account here.** A wrong address, a wrong password and an account that signs in another way now answer exactly alike, so the sign-in form can no longer be used to find out which addresses are registered. The same is now true of confirmation links, passkey sign-in, device sign-in codes and the second-factor steps.

### Changes

- **The sign-in page no longer says when an account signs in without a password.** Telling that apart from a wrong password is what let the form be read as a list of accounts. Whoever signs in with a passkey uses the passkey button, which is on the page as before.

### Fixes

- **Confirming who you are named the wrong reason.** The extra confirmation asked for before a sensitive change said "wrong password" or "invalid code" whatever had really happened, so trying too often, an expired confirmation or an account with nothing set up all read as a typing mistake. Each now says what actually went wrong.
- **Some failures arrived in English.** Messages that came from the server itself were shown as they stood, so a German reader met an English sentence. Every one of them is now translated.

- **A heading between profile questions was drawn as a box to type in.** The form for a new member, and the one a guardian fills in for somebody in their care, showed every heading the station had arranged its questions under as an empty question of its own. Both now lay the questions out the way the rest of the product does, headings and all, and in the order the station arranged them.
- **A guardian could answer questions the station had reserved for its member management.** On the screen for somebody in their care, a question marked as theirs to read but not to write was offered like any other. It is now shown filled in and closed to writing.
- **A monthly or quarterly appointment opened on the wrong day.** Opened without a day named in the address, it showed the next time its weekday came round instead of the day it actually falls on, so the sign-ups, the attendance and the questions on that page all belonged to a day the appointment does not happen. It now opens on the day it next falls on, with the weeks the station is off and the end of the series taken into account.
- **A public survey could not be opened at the address it was handed out with.** The address offered for a survey open to everybody spelled the station's readable name, and only the address spelling its identifier was accepted, so every link copied from the survey's own page led to "not found".
- **A station whose only public thing was a survey showed nothing at all.** A survey open to everybody is drawn inside the station's frame, and a station with no public pages, wiki, calendar, waiting list or blog answered nothing about itself, so the survey's page stayed empty for everybody it was sent to.
- **A choice question limiting the answer to an exact number could not be saved.** Setting "exactly" on a question that takes several answers was refused when the survey was saved, and the survey came back unchanged with no explanation.
- **A survey's tile said it was open after its closing date had passed.** The list showed a survey as taking answers while its own page told every visitor it had closed, because the tile read only whether somebody had closed it by hand. It now reads the dates too, and says when a survey has not started yet.

## v26.19.1

### Improvements

- **Rows and cards that open a page can be opened in a new tab.** Entries in the lists throughout the station now behave as the links they always were: middle-click one to open it in its own tab, right-click to copy its address, reach it with the keyboard, and hear it announced as a link. Nothing about the press itself changes.
- **The public wiki looks like the wiki itself.** Folders and articles open to everybody are now drawn the way the station's own members see them, with the same entries, the same search results, the pictures the station gave its folders and the preview a photo or a document draws on its own tile. The switch between tiles and one entry to a line is there too.
- **A shared link to a public page says what the page is.** The calendar, a blog entry, a wiki article and the waiting list each now carry their own name and a short description, so a link pasted into a chat draws a preview of that page with the station's logo instead of the same nameless card for everything.
- **Public pages arrive with their content.** A station's pages, its calendar, its blog entries and its wiki articles now come from the server complete instead of showing a spinner until the browser has fetched them, which is also what lets a search engine see what is on them.
- **Dates on public pages are the station's own.** An appointment, a blog entry and a wiki article now show the date and time on the station's clock wherever they are read, so an appointment at seven in the evening says seven to a reader in another country as well.

### Fixes

- **The public wiki led back to unreadable addresses.** Opening a folder or an article in a station's public wiki went to an address spelled with the station's internal identifier rather than its name, so a reader who had arrived at the readable address was taken off it and copied the wrong link when sharing the page. Every link on the public pages now uses the readable name wherever the station has one.

## v26.19.0

### New Features

- **A survey or contact form can be sent by link.** Every survey and contact form has a link of its own that opens it on a page of its own, with nothing around it but the station's name. Anybody holding the link can answer; it stands in no menu and is not picked up by search engines. A new link can be made at any time, which ends every copy of the previous one.
- **A public form can be set to answer only at its link.** A survey or contact form is publicly reachable by default, which is what it needs to sit on a public page. Switched off, it answers at its link alone: its own address stops working, so making a new link really does end every way in that was given out. The setting sits with the form's other settings while you write it.
- **A page can be reachable by its link alone.** Beside draft and public, a page can now be set to open for anybody holding its link. Such a page is absent from the station's menu and from its sitemap, and it stands on its own: it has no page above it and none under it. The link can be replaced the same way.
- **A member field on an appointment can be filled in per date.** A field of an appointment that names members can be set to hold its own entry for each date of a repeating appointment, so it can say who drives this week and who drives next. Without the setting one entry holds for the whole series, as before.

### Improvements

- **Standing in a member field puts you on the appointment's list.** Whoever is entered in a field of the appointment that names members counts as taking part: they are on the registration list, they are counted, and the appointment reaches their calendar and their calendar subscription. The place is confirmed at once and is given back by taking the name out of the field rather than by signing off.
- **The calendar subscription reaches a year back.** It used to keep only the last week, so looking up what happened last autumn was impossible. It now covers a year in both directions.
- **Closing a survey to its link says which pages still show it.** A survey sitting on a page stops working there the moment it answers at its link alone, so switching it over now names the pages that still carry it. Those pages say so in place of the survey until somebody takes it off them.
- **A rating, a ranking and a scale can be answered on a public survey.** A survey open to the public offered these three kinds of question when it was written but drew nothing for them when somebody came to answer, so only the text, date and choice questions could be filled in. All six kinds now work wherever a survey is answered.

### Fixes

- **A public survey could offer a send button that could never work.** A survey placed on a public page before it was opened, or left there after it was closed, showed all its questions and a send button, and answering it ended in a message that asked the reader to try again. Such a survey now says plainly that it is not yet open, or that it has closed, and offers nothing to fill in.
- **A link to another page led nowhere.** A card pointing at another page of the station lost the page it was pointing at the moment it was saved, so every one of them showed a stand-in title and went nowhere when clicked. Cards keep their target now and follow it when a page is renamed or moved.
- **Public pages were served after the setting was switched off.** Turning off a station's public pages removed them from the menu and from the sitemap but went on serving every one of them to anybody who still had the address. The setting is now consulted whenever a page is asked for, by its own address or by a link it was sent with.
- **A repeating appointment showed only its next date.** The upcoming list kept one entry per appointment and dropped the rest, so a weekly drill was a single row however far you paged, and asking for more added nothing. The list now runs date by date, ten at a time.
- **Appointments meant for the public stood in the internal list.** The list under `/station/forms` showed surveys and contact forms written for a public page alongside the station's own, and offered to send them by link from there. It now shows the station's own surveys only.
- **Settings that could do nothing were offered on public forms.** A survey or contact form answered without signing in was still offered "answers may be changed" and "an answer is expected", neither of which can work without knowing who answered. Both are now shown only where somebody signs in to answer.
- **Who may answer could be set on a form nobody signs in to answer.** A contact form and a survey on a public page offered the same picker of member types, groups, tags and named people as an internal survey, and nothing anywhere read it: whoever opened the link could answer regardless. The picker is now shown only on surveys the station's own members answer.
- **Leaving a public survey's results led to the wrong list.** The way back from the results of a survey on a public page went to the internal survey list, which does not hold it. It now returns to the list it was opened from.
- **A page under an unpublished one was public.** A page that was published while the page above it was not could still be opened at an address spelling the unpublished page's name, and it appeared in the sitemap. A page is now public only when everything above it is.
- **Every member was told about forms meant for the public.** Opening a contact form or a public survey sent a notification to the whole station about a new form to fill in, pointing at a page that then refused them. Only internal surveys are announced now.

## v26.18.7

### Improvements

- **An appointment and its attendance sheet lead to each other.** The menu on an appointment opens the sheet for the date shown, or starts one where there is none yet, and the menu on a sheet leads back to the appointment on that same date.
- **Signing in from another device asks for a number.** The device that wants to get in shows a two-digit number, and the device approving picks it out of six. Somebody who was only sent a picture of the code cannot see that number, so a forwarded code is no longer enough on its own.
- **Scanning is all the approving device has to do.** The QR code now carries the sign-in code, so the phone opens straight onto what it is about to approve instead of asking for eight characters to be typed in. The code is still shown for anyone who cannot scan.
- **New settings for shared internet connections.** An installation whose members reach the internet through one address can widen the per-address limits on signing in from another device under `auth.deviceHandshake`.

### Security

- **A sign-in code now belongs to one account.** Until now any signed-in member could approve any open code, so a code sent round a group handed over the account of whoever answered it. You give your address or username before the code is made, and only that account can approve it.

### Fixes

- **Attendance could only be taken on the day itself.** The entry for it appeared on an appointment only while today was the date on screen, so a list written up the morning after, or prepared the evening before, had no way in at all. It now offers whichever date the page is showing, and the sheet belongs to that date.
- **Rarer appointments never reached the upcoming list.** The list looked four weeks ahead, so an appointment that comes round once a quarter or once a year was missing from it entirely, although the calendar beside it showed the same appointment as soon as you paged forward. The list now looks as far ahead as it needs to fill the page.
- **Attendance for a repeating appointment was recorded on the wrong date.** Starting the attendance for a weekly appointment dated the sheet to the first date of the series and reopened that same sheet on every later date. Each date now gets its own sheet, dated to the day it covers.
- **Only one device at a time could sign in where an address is shared.** In an office or a hall where everybody reaches the internet through one connection, the second device waiting for approval was refused and then waited for ever without saying why. Every device and every account now has its own allowance.
- **Being asked to slow down looked like a general failure.** A screen that was told it was trying too often showed the same message as any other error and advised fetching a new code, which used up another attempt. It now says that too many attempts were made and waits instead of asking again straight away.
- **Signing in from another device was hidden from some browsers.** The link on the sign-in page only appeared where the browser could hold a passkey, although this way of signing in never needed one. It now shows for everybody.

## v26.18.6

### New Features

- **Survey results by who answered.** The results of an internal survey can be filtered and grouped by the members' type, groups, tags, age and profile answers, so the youth group can be compared with the active members or the answers of the over-40s looked at on their own. Groups show side by side in their own colours, and the view can be bookmarked.

### Improvements

- **Survey exports say who answered.** The spreadsheet or printout of an internal survey's answers now carries each member's type, groups and age beside their name.
- **Pictures open large on a click.** A picture or gallery picture on a page or in an article written with the page editor, and the photo of a lost and found item, opens over the whole screen, uncropped and with its caption. Escape or a click beside it closes it again.
- **Callouts, quotes and captions stand out in a wiki PDF.** Callouts and quotes print in a shaded box with a coloured bar at their side, and the line under a picture prints small and centred beneath it as its caption.

### Changes

- **Markdown files in the wiki are called articles.** The entry in the New menu and the type shown on a tile say "Article" instead of "Markdown file".

### Fixes

- **Pictures were missing from wiki PDFs.** Saving an article as a PDF left out every picture and showed at most its alt text. The station's own pictures now print, scaled to fit the page or at the width they were given.
- **Formatting was lost in wiki PDFs.** Coloured text, highlights and underlining printed as plain text, and a highlight kept its equals signs. They now print as they look in the article.
- **Pictures in articles and news written with the page editor lacked their stored description.** When the picture block said nothing of its own, the alt text and description saved with the picture in the media library showed neither in the article or news entry nor in its search entry, preview or PDF. They now do, as they already did on pages.
- **Tiles grew very large on wide screens.** On a large monitor the wiki kept four columns and lost and found three, so each tile stretched across a large part of the screen. The number of columns now grows with the width of the window.
- **Photos in lost and found were cut off.** An item's photo was cropped to fill its card, which could hide the item itself. The whole photo now shows, scaled down to fit.

## v26.18.5

### New Features

- **Favourites in the wiki.** Any file or folder, including what a partner station shares, can be marked with the star on its tile or at the top of an open file, and is then found in the Favourites folder at the start of the wiki. Only you see your favourites.
- **The wiki shows what its files are.** A picture or a PDF now shows itself on its tile, the picture scaled down and the PDF by its first page, so a folder of sheets can be told apart without opening each one. Files that were already there get their picture the first time somebody opens their folder.

### Improvements

- **Files in the wiki can be downloaded from their tile.** An uploaded file offers a download button on its tile, the way an article already offers its PDF, and hands over the file exactly as it was uploaded.
- **Pictures on pages load at the size they are shown.** A banner, a gallery or a picture on a page now fetches a copy sized for the page rather than the photograph as it was taken, so pages open faster and use less data on a phone.

### Fixes

- **Saving a PDF in the installed app left an empty window.** On Android, saving a PDF from Ember installed to the home screen through Firefox replaced the page with an empty one and saved nothing, and saving any other file reported a failure although it had worked. A PDF now opens in the browser's own viewer, where it can be saved, and a saved file is no longer reported as failed.
- **Saving a filter on the attendance report did nothing.** Saving the filter under a name ended in a general error, and a filter saved earlier could come back without its user types or with only one of its groups. A saved filter now keeps every user type and every group it was saved with, and applies them to the current week, month, quarter or year.

## v26.18.4

### New Features

- **Unsaved writing is kept for you.** What you write on a page, a news entry or a wiki article stays in your browser when you leave without saving, and is offered back when you return. A draft is forgotten once you save, and after a week.

### Improvements

- **Files open on a phone instead of quietly not saving.** A document, a picture or a recording fetched on a phone or tablet now opens in the app itself, with a button to save it from there; a list of values or an archive is handed to the share sheet as before. Downloads that took long enough for the share sheet to be refused used to end in nothing at all.
- **Exports are named after what they hold.** A report, list or sheet arrives as something like `Attendance - January 2026.pdf` instead of the same word every time, so two of them no longer sit side by side as numbered copies. The name follows the language the station's documents are written in.
- **Spreadsheets open the way your software expects them to.** You choose between a semicolon and a comma when you ask for one, and every spreadsheet now carries the mark that makes umlauts open correctly instead of as rubbish.
- **Attendance can be reported by quarter.** The report offers a quarter beside the week, the month and the year.
- **The attendance report can be had as a spreadsheet.** The hours against each name can be exported as a table as well as printed, for anyone who has to add them up somewhere else.
- **The answers to a form can be printed.** They could only be taken away as a spreadsheet before.
- **The attendance report leaves out who was at nothing.** Members with no hours and no appointments no longer fill the summary with empty rows, which is what the monthly tables already did.
- **A picture keeps the words written about it.** Where a file carries an alt text or a caption, a page showing it uses them unless that tile says something of its own.
- **Lists are easier to work through on a phone.** What can be done with a row now stands at the foot of its card, each button across the full width, rather than squeezed in beside the title. The columns on a card have more room between them as well.
- **An appointment's text reads properly in the lists.** Under Appointments → Upcoming and when starting an attendance sheet, a description written with headings, emphasis or a list showed its raw markings, or ran to its full length and pushed the next appointment off the screen. It is now formatted as it was written and cut off after a few lines, the way a news entry already was.
- **Twenty more pictures for a piece of gear.** Trousers, boots, trainers, a t-shirt, a jumper, a cap and socks join the clothing, and an axe, a torch, a ladder, a cone, a jerrycan, a shovel, a rucksack, binoculars, a life ring, an engine, a blue light, a campfire and a map join the equipment. The old stand-ins keep their place under plainer names: the footprints are now Soles and the pool ladder is no longer just Ladder.

### Changes

- **Documents are written in German unless English is asked for.** A station that has set no language received its reports and sheets in English; it now receives them in German. Set the station's language to English to keep them as they were.

### Fixes

- **A table written in a tile was lost.** Writing a table in the text editor stored only the words that were in it, so the rows were gone once the page was saved. A table is now kept as a table.
- **Table cells were far wider than what they held.** A table sized its columns by whichever cell held the longest word, and dragging an edge fought it. The columns now share the width evenly, in the editor and on the published page alike.
- **The save button could move out of reach.** Writing enough in the text editor pushed it past the bottom of the dialog. The editor now applies what you write as you write it and needs no button.
- **A search could keep saying there was nothing to find.** Typing into a picker for kinds, inventories or gear pictures before its list had finished loading could leave it showing no results, even once everything had arrived. It now searches again as soon as the list is there.
- **An attendance sheet for an appointment arrived unmarked.** Opening one left every name open, so whoever ran the evening first had to look up on the appointment who had said they were coming. A sheet now arrives with everybody who accepted marked present, and, where the appointment demanded a registration, everybody who did not accept marked as declined.
- **Adding somebody to a sheet by hand could mark them as declined.** On a sheet for a repeating appointment, this read the answers given for today rather than for the evening the sheet is about, so somebody who had signed off for a different evening arrived as not coming. The answers for the sheet's own day now decide.
- **A loss report's document did not save on an iPhone.** The download that opens the share sheet reached every button but this one, so pressing it on an iPhone or iPad could leave the file unsaved. It now goes the same way as the rest.
- **Exports did nothing on an Android phone.** Pressing a download button could leave a blank tab and no file at all, most of all in a browser built into another app. A report, list or sheet now opens on screen where it can be read, and can still be saved or shared from there.

## v26.18.3

### Improvements

- **A table's column list closes on its own.** It stayed open until its button was pressed again; it now closes on a press anywhere else on the page or on escape. A row's menu also closes when the menu of another row is opened.
- **The column list shows all or none at once.** Two buttons at its top show or hide every column, and a long list spreads over several columns instead of running off the screen.
- **Table filters match what a column holds.** Every column of the member list, an inventory's pieces and an appointment's sign-ups offers the filter its contents call for: dates by day, birth dates also by age, numbers by a range, and choices by their names. Sorting follows the same rule, so numbers and days come out in order and choices in the order they were set up.
- **Tables remember their columns.** Where you allowed storing conveniences, the columns chosen for a table are still chosen on the next visit in the same browser, and the member list keeps its own choice for each tab. The privacy notice lists this once for every table, so it asks for your consent again one time.
- **Tables sort and filter on a phone too.** On a small screen the rows are cards showing the chosen columns, with a sort and a filter control above them.
- **More station lists sort and filter by every column.** The movement queue, borrowed gear, inventory checks, the inventory overview, the inventory member list, waiting lists, registration statistics, former members, two-factor status, feed usage and the board backlog and archive work like the member list: every column header sorts and filters, and the longer ones let you choose their columns.
- **The association and administration lists follow.** The association's member list, storage, movements and gear out at stations, and the administration's applications, two-factor log, API status, data tracking, mail log and beacon figures sort and filter from every column header and let you choose their columns.
- **Applications awaiting a confirmed address say so.** An application whose address has not been confirmed yet no longer shows as waiting like the others, so the two can be told apart and filtered.
- **Beacon figures show accounts and stations.** Two columns that were collected but never shown can be switched on in the column list.

### Changes

- **Sorting and filtering moved into the column headers.** The sort list and filter buttons of the movement queue, the sort buttons of borrowed gear and the sort toggle of inventory checks are gone; the column headers sort and filter instead, and the movement queue filters its items by inventory and its step column by state, whose turn it is and the step reached by name. The inventory member list forgets the columns chosen before this release once.

### Fixes

- **Sign-ups sorted by a date came out of order.** In the table of an appointment's sign-ups, a date column sorted the days as text, so 2 January came before 15 December of the year before. It now sorts by the day.
- **A saved member filter forgot the questions left open.** A saved filter asking for people who had not answered a question came back without that condition when chosen again. It now comes back complete.
- **Grouped inventory ignored the table controls.** Where an inventory's pieces are grouped by kind, choosing columns and sorting or filtering from a column header had no effect. They now apply to every group.
- **Guardians could not open an event's files.** For an event shown only to certain members, a guardian saw it through the children they look after but was refused its files. The files are now handed to a guardian whenever one of their children may see the event.
- **Downloads did nothing on an iPhone.** Pressing a download button on an iPhone or iPad could leave the file unsaved without any message, most of all in the browser built into other apps. The file now opens the share sheet, from where it can be saved to Files or sent on.

## v26.18.2

### New Features

- **A list of people can be drawn with the columns you choose.** Who is coming to an appointment is shown with whatever the station wants beside each name, the register offers the same table, and a selection of columns can be saved under a name and taken away as a sheet to carry or a table for the desk. Only what you are allowed to see is ever offered or written down, and a question you may not read is left out rather than shown empty.

### Fixes

- **A yearly appointment could come up on the wrong day.** For a station whose clock runs ahead of the server's, an evening beginning at midnight counted as the day before, so the anniversary of a yearly appointment fell a day early. The day is now read on the station's own clock.
- **Registration could close a day early.** The check that closes a list a set number of days before an appointment asked the server what day it was rather than the station, so a station ahead of it spent the last hours of the evening being told it was still yesterday and closed its lists one day out.

## v26.18.1

### New Features

- **A partner station can be given places of its own.** An appointment shared with another station can set aside places for it, with or without a limit on how many, and that station then picks which of its own people fill them instead of waiting to be confirmed. Where nothing is set aside, the station holding the appointment confirms each guest itself, as it always did.
- **A station says when its notifications are mailed out.** Under Station → Mailing it names the times of day its gathered notifications go out, seven in the morning and two in the afternoon for instance, or simply every hour. What arrives between two of them waits for the next, so a station that wants one mail a day now gets one mail a day.

### Improvements

- **Giving up a place at an appointment can be taken back.** For five minutes afterwards the sign-off can be undone from the message that appears, and what comes back is the place that was held rather than a fresh sign-up at the end of the queue. The last two buttons that gave a place away on a single press, the one for a whole household and the one on a partner station's appointment, now ask first as the others already did.
- **Being too late to sign up now says who can help.** Trying to sign up again after the list has closed answered with a bare failure. It now says the list is closed and that whoever runs the appointment can still add somebody.
- **A guest from a partner station is treated like a member of the station.** Their sign-up is accepted straight away where the appointment asks for no confirmation, rather than waiting for one that nobody was ever asked to give, and it is refused where the appointment takes no sign-ups, has been called off, or has closed its list. Signing off keeps the record, so the station holding the appointment can tell somebody who left from somebody who never answered.
- **Three more pictures to give a piece of gear.** Headphones, a key and a stapler join the ones a station can choose from, under Equipment and General.
- **People following a cluster hear about its partner stations.** Notifications from a cluster were gathered but never mailed to anybody, so somebody who followed one to keep up with its partners heard nothing at all. They now go out with the same times and settings as a station's.
- **An appointment's files are shown rather than only offered.** Pressing one opens it where it is, so finding out which of four sheets is the map no longer means saving all four. Saving is still a button of its own.
- **Files show what they hold.** Pictures and the first page of a PDF now stand beside a file in an appointment's list and in the media library, instead of a row of identical icons.
- **Choices on an appointment and on a waiting list are written one to a row.** Both still asked for the whole list in a single box, one splitting it at line breaks and the other at commas, so a choice containing a comma quietly became two. They now use the same editor as everywhere else, with a row per choice that can be reordered.
- **The delete button on an appointment's fields sits in one place.** It shared a row that wrapped, so it could end up in the middle of the panel between other settings; it now stays at the top right of the field it belongs to.
- **The news list reads as a list again.** A long entry no longer fills the page: entries are cut to a few lines with an invitation to read on, and the entry's own page is where the rest of it is.

### Changes

- **Notification mail goes out on the hour at the earliest.** An installation set to gather notifications for less than an hour now has its stations written to at the top of the hour instead. Operators relying on a shorter gathering time should know it no longer shortens the wait below that.

### Fixes

- **News from the makers of Ember carried no mark in the list.** The Ember logo appeared once an entry was opened but not on the list it was opened from, so nothing there told such an entry apart from one written at the station.
- **Deleting an account reported problems that were not real.** Removing an account listed several kinds of data it could not clear up, although the database had already removed them and nothing was left behind. The list of what to clear is now checked against the database itself, so it cannot fall out of step again unnoticed.
- **Somebody giving up a place could vanish from the list entirely.** A place that had not been confirmed was removed outright when it was given back, so the registration list was simply one shorter and nothing said who had dropped out, even though the notification about it had gone out. Every place given back now stays on the list as withdrawn, and signing up again works as before.
- **A sheet opened late in the evening was made for the day before.** Starting an attendance from a repeating appointment read the date off the server's clock rather than the station's, so in the last hours before midnight the sheet was opened for the previous occurrence and carried that evening's times. The day is now the station's throughout.

## v26.18.0

### New Features

- **A problem report can carry a picture of the page.** Press for one and the browser asks what to share, offering this tab first so that no dialog of the operating system's is needed, or attach a picture you took yourself; drag over anything that should not be seen and it is painted out before the report is sent. The dialog steps out of the way while the picture is taken, so what is reported is the page and not the dialog. Nothing is ever captured on its own, password fields are covered before the picture is shown at all, and a report without a picture is as it always was.
- **A member can be called by the name everybody actually uses.** Somebody entered in the register as Maximilian and known to the whole station as Max sets a nickname on their profile, and from then on the board, the comments, who is coming on Friday, the notifications and the mails all say Max. A member list says `Maximilian "Max" Hoffmann`, so nobody has to guess who that is. A member sets their own on their profile, whoever looks after them may set one for them, and whoever keeps the station's members may put one right from the member's profile in the administration. Nobody else may, and who wrote it is recorded either way. A station that would rather keep register names throughout can switch the whole thing off, and every nickname is kept rather than deleted.
- **A document still carries the name in the register.** The attendance sheet, the test protocol, the inventory and movement exports and the data handed over under a data request read Maximilian Hoffmann, whatever the screens say. A member who leaves keeps the name the station knew them by in the old entries that name them.
- **An attendance can be started without a template that fits.** Beside the templates there is now a Leere Anwesenheit, which asks in a second step which member types and which groups to enter and then opens the usual pre-filled sheet. The two answers add up, and a station no longer has to keep an empty template around for the purpose.

### Improvements

- **A template says what it provides before you pick it.** Each tile on the new attendance screen now names the groups it enters and the questions it asks, so the choice no longer runs on memory. A template that enters nobody says so.
- **The changelog says when each version was released.** Every entry now carries the day it came out, with the exact time under the pointer, and ends with a link that opens its changes against the release before it on GitHub.
- **A birth date can be shown without the age behind it.** The field now carries a switch for it, on as before, so a station that also asks the age as a question of its own no longer states it twice on one row.
- **A calculated field only offers the settings that reach it.** Nobody writes the answer to one, so it no longer asks whether an answer is expected, whether it may be written, whether a change should be reported, or what it should start out as.
- **A sheet of names stays a sheet of names.** What is outstanding for somebody no longer stands open under every row. A row says how many there are, and a birthday still shows beside the count; pressing it opens the lot. A station of forty people with a swap each had turned the attendance sheet into a page of errands.
- **A swap can be called off while the member is standing there.** Whoever runs the check can drop one from the sheet, which asks first and names the piece. Only swaps where nothing has changed hands are offered there, so there is never anything to put back.
- **A report's picture can be passed on to a beacon, after somebody here has looked at it.** A report carrying one waits in the admin list until it is sent, where more of the picture can be painted out first or the picture dropped from the delivery; a switch in the beacon settings sends them straight out instead. A picture left out of a report is never sent after it.
- **Problem reports are cleaned up.** Thirty days after a report is marked dealt with, it is deleted with its picture. Until now they were kept for good.

### Fixes

- **Picking a photograph held the page still.** Choosing a picture for a profile made the whole page stop answering while it was made small enough to send, with nothing on screen to say so, long enough that people pressed again and asked whether it had worked. The waiting mark now appears before the work starts, and the work itself is handed to another thread where the browser has one.
- **A profile change was reported that nobody had made.** Opening somebody's profile and saving it counted every unanswered question that stayed unanswered as a change, because a question never answered and a question answered with an empty box were stored differently and read as different. An age that counts itself from a date of birth was reported the same way, though nobody can write one. Neither is recorded now, and neither is put in front of anybody to confirm.
- **A guardian could not read the documents of the member they answer for.** The consent, the medical note and everything else a station holds for a child were refused to the person who signs them, and no screen offered them either. They now stand under the guardian's own documents on their profile, to read rather than to add to, and a document hidden from the member is hidden from them too.
- **Somebody could turn a year older the day before their birthday.** On a device set to a timezone behind UTC, the age behind a birth date and the age in a column of its own were both a day ahead of themselves. A birth date is now read as the day it names, wherever the reader sits.
- **An age worked out from a date could show an old number.** A member's profile and the form their answers are given on showed whatever had once been written into the field rather than the number it comes to, and that never changed again. It is now worked out wherever it is shown, and shown without being offered to be typed over.
- **A member opening their own movement was refused four times over.** The page offered the form for picking the replacement part to whoever could see the movement, and that form asks for the whole inventory and everybody at the station to fill itself, so a member got four refusals and a form they could not use. Naming the replacement is now offered only to whoever may read the store it comes off, with a line saying the station enters it otherwise.
- **A member could call off a step that was not theirs.** Every open movement offered the refuse button to anybody looking at it, whichever party the step was waiting on, so a movement could be closed by mistake by somebody who was only watching it. The panel is now shown only to the party whose turn it is, and to whoever may override one.
- **An appointment late in the evening showed none of its sign-ups.** The page worked the appointment's day out on the reader's own clock while everything filed against it is filed on the station's, so an appointment ending after midnight in the reader's timezone, or seen from a country the station is not in, came up with an empty list of registrations and no way to start a checklist or a survey from it. The day is now read off the station's clock throughout.
- **Renaming a date emptied every age worked out from it.** An age field held on to the name of the question it counts from, so renaming that question left the column blank with nothing to say why. It now holds on to the question itself, and existing age fields are picked up as they are.

### Changes

- **A person is spelled one way.** Ember worked out how to write somebody's name in about a hundred and sixty places, each deciding for itself, which is why a list and a picker could disagree about the same member. There is now one place that answers the question and one way to ask it, in Java and in the database alike, and a test that holds the two to the same answer.

## v26.17.3

### Fixes

- **An appointment was written in the server's clock rather than the station's.** An evening running from 09:00 to 14:00 arrived in the notification feed as 07:00 to 12:00, because the machine building the feed keeps UTC and the station's own timezone was never asked for. Times are now written where the appointment takes place, and a station that has named no timezone still reads in UTC. The time on an exported checklist follows the station too, and a calendar file for a station whose timezone cannot be read no longer falls back to the server's.
- **A reminder for an appointment just after midnight went out a day early.** Which day an appointment falls on, and which day it is now, were both worked out in the server's clock, so half past midnight at the station counted as the evening before and every reminder for it was one day out.

## v26.17.2

### Improvements

- **A beacon is now told what a fault actually was.** A fault arrived as a logger name, a level and a count, and for a warning logged without an exception that is everything there is, so several different failures of one class arrived as one row naming none of them. What it was logged with now travels too, with mail addresses taken out.
- **A forwarded problem report arrives with the screen it was written about.** The browser, the size of the window, what the reader was allowed to do and the calls the screen had just made all travel with it, each address stripped of its query the way the page already was. Who wrote it still stays at their station. "Der Knopf tut nichts" names no defect on its own.

### Fixes

- **A link to another screen of this instance was not a link.** Anything written as a path, which is how everything inside Ember is written, lost its address on the way to the screen and arrived as underlined words nobody could follow. The link in the entry Ember writes after an update was one of them. Links to other sites were never affected.
- **A system entry offered a station three buttons that could not work.** Editing it, deleting it and asking who has read it are a station's rights over its own entries, and an entry the instance wrote belongs to no station, so each of them answered "not found". They are no longer offered, and such an entry now carries the Ember logo rather than initials of a name nobody has.
- **A notification wrote the date the way a database writes it.** A reminder for an appointment said it fell on 2026-09-19 rather than on 19.09.2026, as did every other notification carrying a day: new appointments, an answer still wanted, a check to hand back.

## v26.17.1

### Fixes

- **Nothing reported to a beacon ever arrived.** Every fault and every report was refused as unsigned before it could be stored, because a delivery did not carry the key its signature is checked against. The refusal reached no log either, so an operator saw a beacon holding figures and nothing else, even on an instance reporting to itself. Deliveries now carry that key, and a beacon that turns one away or cannot be reached is said so in the log.
- **A problem report could not be passed on by hand.** Reports reached a beacon only as they were written, so anything written before the switch was turned on stayed where it was, with no way to send it. The list now offers what the error log has always offered: see exactly what would leave, then send it.

## v26.17.0

### New Features

- **An event can hand over files.** The route sheet, the form to bring or the plan for the evening is picked or uploaded through the media library and appears on the event page, ready to download. Each file is either for everybody who may see the event, partner stations included, or kept back for the people who run it.
- **The changelog reads German and arrives with the instance.** The page no longer fetches its entries from GitHub out of the reader's browser; it reads them from the instance itself. It stays readable on an installation with no way out, and nobody has to leave an address at GitHub to read it.
- **After an update the news say what changed.** Where an instance has been lifted to a new version, Ember writes one entry for the managers with the changes of exactly that version and a link to the full changelog.

### Changes

- **A new right for what an event keeps internal.** It opens the material an event needs and the files kept back from the room, without allowing anything to be changed. Whoever may edit events holds it already, so nothing has to be granted again; grant it to the people who help run evenings but keep no inventory.
- **A profile question is written once and put to whoever should answer it.** Members → Configuration no longer has a tab per kind of member: the questions stand on one side, each written once, and beside them, for the question you picked, who is asked it, any number of kinds of member and any number of groups, on the same screen an association uses for its own questions. Whether an answer is expected, how wide the field is drawn and whether that audience may write to it can each differ per audience, and the order of every form is that form's own.
- **A new question is asked of nobody until you say who.** It is written down and reaches no profile until an audience is named, which the list says at the row rather than leaving it to be noticed. A trial member is now a kind of their own, so a station can ask them less than it asks a member.
- **A form is arranged where it is read.** The preview beside the questions is the form itself: drag a field to put it where it belongs, pull its right edge to set how wide it is drawn, and drop in a spacer to push what follows it along, so two questions line up under two others.
- **Several questions can be put to an audience in one go.** Tick them in the list, choose a kind of member or a group, and every one of them is asked of that audience at once.

### Fixes

- **The same question could stand on one profile twice.** Where a station had written the same question once for one kind of member and once for another, somebody who counts as both met it twice, and the two copies collected different answers to what reads as one question. Questions of the same name and type are merged into one on update, keeping the answer that was filled in where only one of them was; the state of the questions and their answers from before the merge is written to a file in the data volume first.
- **What an appointment is missing offered a button that refused the person pressing it.** Asking the association for the gear an evening lacks is now offered only to the people who may ask for gear at all; everybody else still sees what is missing.
- **A sheet filled in later carried the wrong date among the past ones.** An evening written down days or weeks afterwards was listed under the date somebody typed it in rather than the date it happened, and sorted among that week's sheets, so an evening in July sat at the top showing September. Past sheets now carry their own date and run newest evening first.
- **Problem reports were never passed on to a beacon.** Switching on "Pass problem reports on automatically" stored the choice and changed nothing: a report somebody wrote was filed on the instance and went no further, so a beacon collected faults and figures but never a word anybody had written. Reports are now passed on as they are written, and the query string of the page is left behind.
- **A beacon turned away everything reported to it.** Unless the instance happened to report to itself, every signed delivery was refused as addressed to another beacon, so operators saw an empty beacon with nothing to say why. A beacon now weighs a delivery against its own address, which is the one in `api.baseUrl`.

## v26.16.0

### New Features

- **A device can be signed in from one you already hold.** The device shows a short code and a QR, you open `Account → Security → Unlock a new device` on a device you are already signed in on and type the code there. The new device is signed in without a passkey being created on it, which is what a borrowed or shared machine wants, and the sign-in ends when the session does.
- **A guardian can sign in a member in their care, and confirm for them.** The same screen asks whom the sign-in is for, offering the people the guardian already manages and still allowed to sign in. It is the way a child with no password of their own gets onto the machine in the hall, and the guardian's device is what answers when that child is later asked to confirm something.
- **A sensitive action can be confirmed on another device.** Where an account has no password and no passkey on the machine in front of it, the confirmation dialog now offers confirming on a device it is already signed in on. That device shows what it is confirming and answers with its own passkey or password.
- **An attendance sheet can be printed to be signed by hand.** The export now asks how the sheet should look: with a column to sign in, with a heading of its own or a blank line to write one on, and with as many empty lines as the evening might need for people who are not on the list. A sheet meant for signing leaves the recorded status off, because what is written on the paper is what counts.
- **Every kind of movement can be started, not only swaps.** A wizard asks what should happen, with whom, about which piece and why, and then draws the chain those answers lead to before anything is written. Handing gear out, taking it back, swapping it and asking the association above for a piece all start the same way, and a combination the station has no chain for says so instead of failing.
- **One queue for everything under way.** Inventory → Movements lists every movement with the state it has reached, whose turn it is now, and since when. The button on the row carries the name of the next step, so pressing it says what has happened, and a manager can put a movement right when the gear is in reality somewhere else than the record says.
- **Gear can be given a picture.** An inventory, and each kind inside a collection, can be given an icon and a colour. Wherever a piece is named after that, in a picker, a list or the queue, it carries that picture along with its size and the identifier written on it.
- **A hand-out can be planned rather than done.** Every screen that assigns gear to a member now offers the same choice: hand the piece over now, or promise it. A promised piece stays on the shelf, is marked as spoken for so nobody else is given it, and the handing over is confirmed later.
- **An order that arrives sets the hand-out going.** Marking a procurement as arrived no longer writes the piece straight onto the member. It records what turned up and starts the hand-out, so the piece stays on the shelf, spoken for, until somebody gives it to them and says so.
- **A waiting list can be kept without any mail.** A switch in the list's settings stops everything it would send, so a public registration lands without a confirmation link and an invitation is passed on by hand. The reminders that ask whether somebody is still interested stop with it, and nobody is removed for leaving one unanswered.

### Improvements

- **What is outstanding with a member names the step it is on.** Beside a name on the attendance list and in the quick check, the button now carries the name of the step it walks, along with the piece it is about and the size written on it. Only what happens with the member in the room is shown, so a piece travelling between the station and the association no longer stands beside their name.
- **Exported PDFs can leave the address of the installation off.** A switch in the station's settings drops it from the foot of every export, and the attendance export can differ from that for one document. Everything else the footer carries stays: the logo, the station's name, who made the document and which page it is.
- **The inventory and item pickers are searched and walked with the keyboard.** Arrow keys walk the list, Enter takes the highlighted entry and Escape closes, so the usual case is a few letters and Enter. The picked entry is shown the same way as the list: picture, name, size and identifier.
- **Every place that asks which member now asks the same way.** A member is chosen from one menu throughout the product: a face, the name in the colour their group gives it, and a search that is always there, in place of the dropdowns of several hundred lines that some screens still offered. Arrow keys walk the list, Enter takes the highlighted person and Escape closes, so the usual case is three letters and Enter.
- **Choosing several members shows who is chosen.** Where a screen takes more than one person, each one appears as a removable chip above the search, folded away past five so a group of fifty stays a field rather than a wall.
- **A movement says whose gear it is about, by name.** The queue, the movement page and the drawing of its chain name the station or the association that owns the piece, in place of the word "owner". The page also names both ends of a swap: the piece going back, and the piece asked for with its size, even before one has been picked.
- **A movement records when it last moved.** Beside the day it started, a row says when somebody last took it a step further, which is what tells a movement that is waiting from one that has been forgotten.
- **Picking a replacement only offers pieces that can be given.** The search on the step that asks which piece arrived is now limited to free pieces of the same inventory and the same owner: nothing on a member, nothing reported missing, nothing another movement has already promised, and nothing out of a different kind of gear.
- **A name in the inventory leads to what that person is holding.** The lists of gear, the queue and the overview all link the member's name to their inventory, which several of them did not.
- **Tags are called tags.** The word "Schlagwörter" is gone from the German interface, and the column of them appears on an inventory only where something in it wears one.
- **A public registration can be made without an address.** On a waiting list that sends no mail the form no longer insists on an e-mail address, and the registration reaches the station at once, where it waits to be accepted as before.

### Changes

- **The exchange page is gone and movements stand in its place.** Everything the exchange list did is on Inventory → Movements, for every kind of movement rather than swaps alone. The five statuses a swap used to carry are gone with it: where a movement stands is the step it is on, which is read off where the pieces actually are.
- **The right to work on exchanges is now the right to work on movements.** Anyone who held the old right keeps the new one, and station and association rights are renamed in the same way, so nothing has to be granted again.
- **The inventory menu is regrouped.** The daily work stands at the top, the checks sit together, the settings pages (inventories, flows, requirements) sit under one heading, and lending has its own. The pages themselves are unchanged.

### Fixes

- **The manager step of member creation offered the whole station.** It promised existing managers and listed every member instead, as cards with no way to search them, which on a station of any size was unusable. It now opens on the guardians, with every other kind one filter away.
- **A column of an inventory list showed the wrong thing under its heading.** The list of gear in an inventory had a heading for tags but no cell for them, so every value after it slid one column to the left and the person holding a piece appeared as its tag. The columns and the values line up again, and a tag added to a piece now shows without leaving the page.

## v26.15.2

### Fixes

- **A switched inventory could refuse its own exchanges.** In an inventory switched between the station's own gear and the gear of the body above it after items were created, an exchange could be refused when the arriving piece was recorded, and a piece that had gone back to a body outside Ember could stay on the shelf as stock. Switching an inventory now rewrites the owner on the items it holds, borrowed gear excepted, a replacement is owned by whoever the inventory says it holds gear of, and the upgrade brings existing records into line and clears the dead stock those finished exchanges piled up.

## v26.15.1

### Improvements

- **The requirements page lists registrations short of an answer.** A registration owing an answer to a question its appointment gained later now stands on the post-login requirements page as well, for the reader and for everyone they answer for. The button beside it opens the appointment where the answer is given.

## v26.15.0

### New Features

- **An instance can report to a beacon.** A beacon is an Ember instance that others report their faults to, so a fault thirty installations hit can be told apart from one that happened once. Switched on under Administration and pointed at `https://ember-panel.de` by default, and switched off nothing whatsoever leaves the instance.
- **Errors are forwarded by hand or on their own.** In the error log each entry has a send button, several can be ticked and sent together, and one switch forwards each new one as it appears. Before anything is sent the exact contents are shown, because an error message quotes what failed and that is sometimes an address or a name.
- **A daily count of how much an instance holds.** Switched on, an instance reports once a day how many accounts, stations, members and pieces of equipment it has. The counts travel as ranges such as `10-50` rather than exact numbers, and each station and instance carries an identifier used for this and nothing else, so the figures say how much without saying whose.
- **An instance can be a beacon itself.** Switched on, it accepts what others report and gathers it under Administration, where a fault names how many installations met it and in which versions, forwarded reports can be answered by writing to the operator who sent them, and the daily figures build a picture over time.
- **The document store has rights of its own.** Reading and editing documents can now be granted apart from the member list, so whoever keeps the station's test certificates can be given the store without being given sight of the people in it. The documents that name a member sit behind rights of their own again, so granting somebody the store does not hand them anybody's paperwork.
- **The document store is a module.** It can be switched off for a station that does not use it, which hides the page and closes the addresses behind it, the way the other modules already work.
- **Paperwork that arrives by mail files itself.** Under `Manage → Mail import` a station connects a mailbox once, says which senders it trusts and which kinds of file it wants, and every attachment that passes becomes a document by itself. The text of a message is never read, never stored and never searched: what is kept of a message is who sent it, what it was called, and the files that hung off it.
- **A log that says what became of every attachment.** Each one that was looked at is listed with its answer: filed, already there, sender not allowed, no rule matched, wrong kind of file, too large, too small, no attachment, no room left. A rule that quietly files nothing is the likeliest thing to go wrong, and this is what answers it.
- **A document says where it came from.** One that arrived by mail shows the address it came from and the day it arrived, in place of the uploader it never had.

### Improvements

- **A movement can be put on the right flow.** A movement that set out on a flow meant for somebody else's gear walks steps that mean nothing for the piece it carries. Whoever manages the inventory can now move it across from the movement's own page and say which step it continues on, instead of forcing those steps through or cancelling it.
- **A flow can be put back as it was prepared.** A flow that was edited, or one written before the prepared version changed, can be set back to it. Movements still under way are carried over to the step that means what theirs meant, and where that is not clear the page asks rather than guessing.
- **A flow is drawn, not only listed.** Each flow now shows the journey the piece takes: a column for the owner, the post, the station and the member, with the outgoing piece on one line and the arriving one on another. An exchange moves two pieces in opposite directions at once, which a list of steps could not show.
- **Moving an exchange on starts at the next step.** The step the exchange would take anyway is filled in, so the usual case is one press instead of picking the same answer every time. The later steps are still there for an exchange that skips one.
- **The document page can show the station's own paperwork on its own.** A switch on the page narrows the list to the documents that belong to nobody in particular, which is what a test certificate or a service agreement is. Without it the station's own papers were mixed in among the documents of every member.

### Changes

- **The flows page says on each flow what it is for.** The table that pointed each combination of owner, purpose and counterparty at a flow is gone, and each flow now carries that line itself. There was exactly one flow per combination, so the choice it offered was one nobody wanted and one that let a flow written for one case be pointed at another.

### Fixes

- **The station's own gear could take the wrong flow.** In an inventory that holds both the station's own gear and that of the body above it, a movement of the station's own piece followed the flow written for the other one, which asks for steps such as sending it away that gear never leaving the station cannot take. The flow now follows the piece rather than the inventory it sits in.
- **Two labels on the exchange list did not line up when they wrapped.** On a narrow screen the second one sat slightly indented under the first, with nothing between them.
- **The error log was unreadable on a phone.** Each entry cut its message off at the width of the screen, which on a phone left barely a word of it, and the full messages behind an entry were cut the same way with only a hover to reveal them, which a phone does not have. Messages now wrap where there is no room for them on one line.
- **The error log filled up with strangers rattling the doors.** Any instance reachable from the internet is asked for credentials files and administration pages belonging to software it is not, and each of those refusals arrived as a fault of its own, burying the ones worth reading. Those addresses are now answered as before but no longer written down as faults.
- **An error log entry offered to open when it had nothing inside.** Entries with no stacktrace and a single message still showed the arrow and answered a click with an empty panel. They no longer invite one.
- **Deleting a member left their documents in the store.** They stayed bound to somebody who no longer existed, so nothing could reach them and nothing tidied them away; deletion now follows the same rule as marking a member former, keeping what was marked to keep and removing the rest.
- **A mistyped address sent visitors to the login screen.** Somebody not signed in who followed a broken link, or typed an address wrong, was taken to the sign-in page with the bad address carried along instead of being told the page does not exist. The page that explains it now stays.
- **An exchange could refuse every attempt to move it on.** Where the step asking which piece arrived comes before the last one, the screen offered no field to name that piece, so pressing on answered with an error about naming it and the exchange sat where it was. The screen now asks for the piece whenever the exchange is standing on the step that wants it, wherever in the chain that falls.

### Security

- **Unlocking a device now asks for a proof every time.** Approving a device used to pass on the strength of a confirmation given earlier in the session, so somebody who had confirmed something minutes before was never asked again. It now asks for a passkey, a factor or a password at the moment of approving, and that answer buys exactly one approval. Operators can set the window it counts for with `auth.twoFactor.localProofFreshnessSeconds`.
- **A device that was let in by another one cannot let in a third.** Confirming on another device never satisfies the approval screen, and a session that was itself signed in this way may never approve anything, whatever it proves later. Without both rules two devices could vouch for each other in a circle and nobody would ever have to prove anything again.
- **Ending every session also stops a grant that was already approved.** Up to ten minutes can pass between somebody approving a device and that device collecting what it was given. Revoking every session, changing the password and the administrator's reset now void anything still waiting, so the action somebody takes when they are worried is not the one it survives.
- **A confirmation given on another device answers only what it was shown.** The approving screen names the kind of action being confirmed, in the product's own words rather than any the asking side supplied, and the answer counts for that kind alone. Somebody talked into confirming a small thing has not confirmed a large one at the same time.
- **Every sign-in from another device is written down and its owner told.** The record names the account that was signed in, the device and the person who approved it, and outlives the short-lived request itself. A mail goes to the account saying a device was signed in, which says plainly that nothing was stored on it.
- **A feed address no longer leaves its key in the statistics.** The address of a personal calendar feed carries the token that opens it, and the endpoint statistics recorded addresses as they were requested, so every subscriber's key was written down and every subscription counted as an endpoint of its own. Such a token is now replaced by a placeholder, the way a number or an identifier already was.
- **Nothing leaves an instance unasked.** Every beacon switch is off until an operator sets it under Administration, forwarded reports carry no name, no member and no station and their page addresses travel without query strings, and the contact that travels with a report is the operator's own so that a beacon can write back without anybody's members being named.
- **A mailbox password is never kept in the clear, and only trusted senders may file anything.** Mail import needs `storage.credentialEncryptionKey` set: without it the page refuses to save a mailbox rather than storing the password anyway. A rule accepts one address, or every address at one domain, and nothing wider can be written, so no rule can be made to take files from anybody who asks. A rule naming no sender accepts nothing.
- **A mailbox can demand that mail be signed.** The address a message says it comes from is written by whoever sent it, so a mailbox can be set to file only messages carrying a valid signature of that same domain. It is off unless a station turns it on, because correspondents who do not sign their mail would otherwise be refused along with the forgeries.
- **What a file is, is read from the file.** The kind of an attachment is decided by its first bytes and not by its name or by what the mail claims, and one whose name contradicts its contents is refused. Operators can bound the whole feature with `mailImport.enabled`, `mailImport.minimumIntervalMinutes`, `mailImport.maxAttachmentsPerCycle`, `mailImport.timeoutSeconds` and `mailImport.logRetentionDays`.

## v26.14.4

### Improvements

- **A guardian can be given members to look after from their own page.** Their page used to list them and offer nothing, so the link could only be made from each member in turn. It is the same link either way round, and naming a guardian on a member's page still works as before.
- **Two more ready-made sets of member fields.** The member settings offer a first aid course, with the date it was taken and the hours it ran to, and the portable pump operator qualification with its date, beside the sets that were already there.

### Changes

- **Both member pages ask about guardians the same way.** The tab for it while editing a member carried its own layout and its own name; it now looks and reads like the one on the member's own page, which names the people rather than the pairing.

## v26.14.3

### Improvements

- **A place given back is written down.** Somebody who takes back a place an appointment had confirmed is now recorded as having withdrawn, beside those who were turned down, instead of disappearing from the list as though they had never signed up. A registration still waiting on an answer is removed as before, since nothing had been given away.
- **A confirmed place can only be taken back, not declined.** Once an appointment has confirmed somebody, answering no records a withdrawal rather than a declination, so the list keeps apart the people who never had a place and the people who gave one up.
- **A registration says when it was made.** The date beside somebody on an appointment's registration list is now the moment they signed up or said no, not the day the appointment runs, which was the same for everybody on the list and told the reader nothing.
- **A registration notice names the member.** The notice on the dashboard and in the feed says who signed up or gave their place back. Whoever runs an appointment was told only its name and the new answer, which for a station of forty people did not say whose answer it was.
- **A ticket takes several attachments at once.** The attachment picker on a ticket accepts more than one file per go and adds all of them in one step. It used to take a single file each time it was opened.

### Fixes

- **An address that does not exist showed a bare error page.** A mistyped or outdated link ended on a plain page carrying none of Ember's own navigation. Ember now answers a missing address, and any other error, with its own page, keeping the usual header and footer and offering a way back to the start.
- **The file picker turned away a member who only works on boards.** Opening it to put a picture on a ticket answered with an error naming permissions for pages, news and the wiki, and the picker stayed empty even of the files that member had uploaded themselves. It now asks only for what the member may read, so it opens and their files are in it.
- **A withdrawal showed as untranslated text on the dashboard.** The notice about somebody taking their place back had no German word for that state and printed an internal one instead.

## v26.14.2

### New Features

- **An attendance sheet can say what being there is worth.** Where hours stand in for something that is paid, the clock is not always the number that is owed, so a sheet takes a figure of its own: a weekend that runs from Friday evening to Sunday afternoon counts as sixteen hours rather than forty-six. The times on the sheet stay what they were, and somebody who was there for part of it counts their share.
- **A sheet can be recorded over several days.** Choosing a template now asks when the sheet runs, with both ends carrying their date and prefilled from the current time and the length that template last ran for. A camp or a weekend duty can be written down without an appointment behind it, which was not possible before.

### Improvements

- **The times of a sheet belong to the sheet.** Beginning and end can be corrected on any sheet, including one an appointment opened, and where they no longer match the appointment its own times are shown beside them and can be taken back with one click. Until now a sheet made from an appointment could not be moved by so much as a minute.
- **A sheet over several days shows the day beside every time.** Arrival and departure, in the sheet, in its exported document and in the report, carry the day they happened on, and the report names both days of the sheet.
- **An appointment cannot end before it begins.** The editor says so beside the end, and an appointment sent that way is refused. Running past midnight or over several days is still allowed, because that is what a camp is.

### Changes

- **An instance asks about a new release once an hour.** It used to ask every six hours, so a release could sit unnoticed for most of a day. One request an hour is far below what the interface allows an instance that identifies itself to nobody, and `updates.checkIntervalHours` still sets any span between an hour and a week.

### Fixes

- **An arrival written on an older sheet landed on today.** Typing when somebody came or went on a sheet from an earlier day put that moment on the current date, so the hours counted from it came out as nothing at all or as several days. The time now belongs to the day its sheet runs on.
- **Correcting the beginning or end of an older sheet moved the sheet itself.** The corrected time was placed on the current day, which carried the whole sheet with it and could move it into another month of the report. Both ends are now written with their date and stay where they are.
- **A sheet opened from a repeating appointment carried the wrong date.** It took the appointment's stored date, which is the day somebody first set the series up, so the sheet was opened for an evening long past and counted in that month of the report. A sheet now runs on the day it is opened for, keeping the appointment's time of day and its length.
- **A sheet opened from a template had no length.** It began and ended at the moment it was opened, so everybody on it counted zero hours unless each of their times was written down by hand. The sheet is now asked when it runs.

## v26.14.1

### New Features

- **An appointment asks for an answer that is still missing.** A question added to an appointment after somebody has signed up leaves their registration short of an answer: they and whoever answers for them are told once, the registration is marked on the dashboard and in the organiser's list, and the appointment's page says beside their answer that one is wanted. It can be given there even after registration has closed, because the question is younger than the deadline.

### Improvements

- **Every question is answered in the same box.** A date opens a calendar, a time offers a clock, a long answer gets room for several lines and a question naming members offers a searchable picker, on the member profile, the attendance sheet, an appointment, the waiting list and the equipment fields alike. Until now each of those screens drew its own box, and some of them were missing the control the question called for.
- **The choices of a question are written one to a line of their own.** Everywhere a question offers a set of answers, they are now typed into a list that can be added to, reordered and thinned out, instead of one box of text pulled apart afterwards. It is the same list on an appointment, on an attendance sheet, in the member settings, on a survey question, on a quiz question and on an equipment field, each keeping what it carries beside an answer.
- **Answers to an appointment's questions can be corrected from the appointment itself.** Beside the answer already given stands a button that opens the questions again, for the member and for whoever answers for them. Until now a wrong answer could only be put right by whoever runs the appointment.
- **A member's page says whom they look after.** For somebody who looks after other members, the tab that asked after guardians reads Managed Members and lists them, each opening their own page. It used to ask a question that had no answer for them, and said nothing about the people they actually manage.

### Changes

- **Answers are measured against the question they answer, everywhere.** A date field takes a date, a choice takes one of the choices written down, and a number stays inside the range printed beside it, on the member profile, the attendance sheet, the waiting list, the equipment fields and the appointment questions alike. Only what a save actually changes is measured, so an answer stored before this is left exactly where it is.
- **A question whose answer only organisers may read is now asked of whoever registers.** The setting says who may read the answer, and it used to keep the question out of the sign-up form as well, so the one person who could answer it never saw it. The answers stay unreadable to everybody but the organisers and the household they are about.

### Fixes

- **An attendance field could only ever offer one choice.** Its settings asked for a comma-separated list and the field took a single line, while what was saved was split on line breaks, so "A, B, C" became one choice called "A, B, C" and a second one could not be typed at all. The choices are written one per line of their own now, and an existing field keeps the choices it has.
- **A starting value the question would refuse could be set on it.** A choice could be given a starting value that is not one of its choices and a number one outside its range, and the refusal came later, at somebody else's screen, in words about an answer they had not given. Such a value is now picked from the choices themselves and refused where it is set, on an appointment's questions, its own fields, the templates behind both, and what an appointment fills an attendance sheet with.
- **An appointment could carry an answer its own field does not offer.** A field of an appointment offering red or blue took yellow, and a date field took a word that is not a date, and both travelled on into every list and export. What stands in a field of an appointment is measured against that field.
- **Saving the questions of an appointment threw away every answer already given.** Moving a question, adding one or correcting a spelling rewrote the whole set, and every registration lost what it had answered. A question that comes back under the name it had now keeps its answers.
- **An appointment showed an empty answer box.** Where nobody in the household had answered and registration had closed, the block for the answer stood there with nothing in it and nothing to press. It is left out where there is neither an answer to show nor one that can still be given.
- **An attendance check named swaps the member could do nothing about.** Beside a name stood every swap that member had running, including the ones whose piece is on the station's shelf or in the post, which nobody standing in the hall can settle. Only a swap the member is holding the piece of, or one whose next step puts a piece into their hands, is named now.
- **A sheet opened from an appointment left out the people its answers named.** Where an appointment answered a question tied to a field that adds the people it names to the attendance automatically, they reached the sheet only once somebody pressed the button that fills it in from the appointment. They are written down as present the moment the sheet is opened.
- **The trial evenings on a waiting list were counted short.** The number went up only when somebody pressed present on a sheet by hand, so an evening recorded any other way never counted, and taking a mark back left the number standing. It is now read off the attendance sheets themselves, and says what they say.
- **A row of tabs was unusable on a narrow screen.** On a phone the tabs of a page were squeezed together until their labels ran into each other and the ones at the end could not be reached at all. The row now scrolls sideways instead.
- **The storage overview named several kinds of file by a code.** The media library, member documents, inventory receipts and station logos were listed under an internal code and drawn in the same grey as each other, so the breakdown could not be read. They are named and given a colour of their own now, and the quota for the media library is labelled for what it actually limits rather than for pages.

## v26.14.0

### New Features

- **An attendance says what is still open with the person standing in front of you.** Beside a name, on the list and in the quick check alike, stands what that member still has running: a swap and what it is waiting on, a found item of theirs waiting to be collected, and a birthday in the last six days, said as today, yesterday or the number of days. Two of them can be dealt with on the spot, moving a swap a step on, which where the replacement is ready is the handover itself, and signing a found item over; everything is shown and offered only to somebody who holds the rights that part of Ember asks of them anyway, so whoever only ticks names off sees the list exactly as before.
- **The footer says when a newer version has been released.** Whoever administers a station is shown the new version number and a link to it, so an instance no longer sits on an old release because nobody was watching for one. The check runs on its own every few hours and never while a page is loading, so a slow or unreachable answer costs nobody anything; `updates.enabled` switches it off entirely for an installation with no outbound access, and `updates.checkIntervalHours` and `updates.repository` set how often it asks and which repository it asks about.
- **An attendance sheet closes once its evening is old.** After a configurable span, seven days unless an operator says otherwise, a sheet stops taking changes: no statuses, no times, no fields, and no new names. Whoever manages attendance can reopen one for the same span again or close it before its time, so a late correction is still possible and is a decision somebody makes rather than something anybody can do for months.
- **Two instances can now be connected with a code.** An invite code carries the address of the instance that made it, so entering one that came from somewhere else reaches that instance, redeems the code there, and puts the connection in place on both sides. A code works exactly once, and where the two instances cannot reach each other or run federation versions that do not fit together, the dialog says which of those it is.
- **An appointment says what it needs, and the panel answers for that evening.** Beside the sign-ups of a date there is now a list of the equipment it takes: a named piece, four of one kind, or a count out of an inventory, each found by typing part of its name and set against how many pieces the station actually has, so asking for more than there are is said where it is typed rather than discovered on the Saturday; it stands where the station runs an inventory and the reader may read it, and anything it could not read or write says why rather than reading as a date that needs nothing. A weekly date is written once and holds for every evening it produces, and each line carries how many hours before and after the date the gear is actually away, because the radios are fetched the evening before and come back on the Monday.
- **What a date is short of is collected from the partner stations.** Where a line still misses something, a button leads to a screen that shows what the partners offer, counted by kind of thing rather than by drawer, and lets a list be put together across several of them. Nothing is held while the list grows: what it asks for is counted again just before it goes out, what has moved is shown rather than quietly dropped, and the send button says how many requests it will make, one per station, or why it cannot send at all.
- **Lists made out of who is coming.** The sign-ups of an appointment carry a menu that turns the people holding a place on that one evening into a checklist to tick off, or into a survey addressed to exactly them. The set is taken as it stands, so the dialog says how many people come across, who cannot be carried over, and that anybody signing up later is added by hand.
- **A drawer of different things says what kind each piece is.** An inventory holding six blue radios, five green ones and a charging station can give every piece an Art beside its name, which leaves "Pager 01" reading as "Pager 01" while making "the blue ones" something that can be counted and asked for; an empty Art is perfectly normal and most pieces will have none. A tidying screen under Inventory lists the names actually written on the pieces with a count each, which is where one word spelled two ways shows itself, and bringing them together writes the chosen name onto those pieces so the misspelling leaves every list and export as well.
- **A checklist can be tied to one evening of an appointment.** Instead of describing who belongs on it by role, group or name, a list can now name an appointment and a date, and Refresh brings in everybody who has taken a place since. Somebody who cancels keeps their row and is marked as no longer belonging, so nothing already ticked off is lost, and what a list is made of can now be changed after it exists.
- **A station decides what it offers its partner stations.** An inventory, one kind of thing in it, or a single piece can now be put on offer, to every partner station or only to named ones, and the narrower decision wins, so the drawer goes out while the good radios stay. The switch stands on the inventory itself, in the list under Inventory and on the inventory's own page, each saying what it is offered as; an inventory holding only gear of the body above the station offers none, because a station cannot lend what is not its own. One screen under Inventory, Lending lists everything the station currently offers and everything it keeps.
- **Members can answer for their own equipment from home.** Whoever looks after the equipment can ask members to go through what is recorded against their name and say, piece by piece, whether they still have it, whether it no longer fits, whether it is broken, whether it has gone missing, or whether they are holding something nobody wrote down; where that kind of gear comes in sizes the real size is picked from a box rather than written into a sentence, both for a piece nobody wrote down and for one the record has at the wrong size, so a shirt written down as 128 that is really a 134 is put right as a size and not as a note somebody has to read, both "no longer fits" and "is broken" raise the same swap saying which of the two it was and letting a broken piece come back in the same size, a report of a missing piece and a swap both take effect at once except on a line where the size is being put right, where the line says so and the report goes out once the station has taken the correction, so that it carries the size the member actually holds rather than the one they have just corrected, a guardian answers for anybody in their care, and the answers can be saved and finished later. The submission goes back to the station, where it is read line by line and either taken, put right where the record was wrong, or sent back with a reason, and approving the last line writes a real check carrying both names, the person who reported it and the person who signed it off.
- **An invitation from the waiting list names an evening and can be answered.** Inviting somebody now picks one appointment and date out of what is coming up, adds a time to be there, and sends a proper invitation carrying all of it, without putting anybody on the attendee list or on the roster. They answer from the link in that mail without signing in, with "I am coming", "the date does not suit" or "not interested", and the answer shows beside their entry where the waiting list is already being read.
- **Several wiki entries can be marked and handled together.** A folder being browsed now offers a marking mode: every entry gets a box, holding shift marks a whole stretch, and folders and files can be marked side by side. The bar that appears moves the whole selection into one folder, adds and removes tags across it, or puts all of it in the trash after saying how many entries that really is with folder contents counted, and it names afterwards which entries had to stay behind and why.
- **Deleted wiki entries wait in a trash.** Deleting a folder or an article no longer takes it away at once: it goes to a trash reached from the bin above the listing, where anyone who was allowed to delete it can put it back with everything that went down with it, references, tags and version history included. The header says how much storage the trash is still holding and offers to empty it, because those files are still on disk and still count against the station's room, and what waits there is cleared out for good after `trashRetentionDays`, thirty days unless the operator sets otherwise.

### Improvements

- **Date columns filter by year, month and day.** Instead of one checkbox per single date, a date column's filter offers whole years and months, expandable down to the day, plus a range where "from" includes the chosen day and "before" excludes it. This holds for the member list and the inventory tables alike.
- **A birth date shows the age and can filter by it.** Birth date columns carry the current age beside the date, and their filter can also bound the current age and the calendar age, the age on December 31 of the running year: "at least" includes the value, "below" excludes it.
- **A quick check can step back to the piece before.** A wrong tap on the walk through somebody's equipment used to stand until the whole check was closed and reopened from the list behind it. One step back is now offered, which puts the walk on the piece it just left and takes off what was said about it.
- **How long a setup link lasts is set in the browser.** The time somebody has to follow the link in their setup mail could only be changed in the file on the server. It now sits under Settings, Security, Tokens with the other lifetimes, between one and thirty days.
- **Entering somebody and telling them about it can now happen on different days.** Writing a member down always sent the mail with the setup link at once, which is wrong for a whole year group written in before the term starts. Entering one member, entering a batch and reading a list out of a spreadsheet each now offer to hold that mail back, still sending it at once unless somebody says otherwise, and the button in the member list sends it when the station is ready, making a fresh link at that moment.
- **The member list says when a setup link has run out.** A member who had never been written to and one whose link expired weeks ago looked exactly alike, so nobody knew which of them was waiting on a mail that no longer works. An expired link is now marked with its own symbol and the words beside the name, and the button that sends the mail again turns red.
- **A line of an appointment counts borrowed equipment towards itself.** Fourteen needed, ten of our own, four borrowed from a partner and nothing outstanding is one answer rather than two, so a list stops reporting a shortfall that was settled a week ago. Two dates that both plan the same trailer for the same weekend are not stopped from writing it down: the shortage is shown with the other date named, which is what makes it something anybody can act on beforehand.
- **A partner's offer is counted by kind of thing.** Browsing what a partner lends used to answer with one number per drawer, which for a drawer holding radios, a charger and a case said nothing useful. It now answers a row per kind, so asking for four blue ones is a request that can be filled with four blue ones.
- **A request tells the asked station what it is for.** Alongside the dates it now carries the name of the date it was collected for, which is the thing that decides a yes. Nothing else about the appointment travels: not the sign-ups, not the questions, not the description.
- **An inventory says whether it holds one thing or many different ones.** Requirements, procurements and exchanges only mean something for a shelf of the same thing in many copies, and they were offered just as readily on a drawer of odds and ends, where "everybody needs one" and "order three more" say nothing at all. The two are called uniform and collection wherever they are named, every inventory starts as a uniform one, so nothing changes until a station marks a drawer as a drawer, and the three then stop offering themselves for it.
- **A size says at a glance how much of it is still free.** The table by size under an inventory now draws a thin strip beneath each size, splitting that size's stock into what is free, what members are holding, and what is out on loan or missing. The three counts stand in the strip's own label as well, so it reads without telling the colours apart, and a size nothing is kept in draws nothing rather than reading as full or as empty.
- **An appointment can be announced from its own page.** The menu beside a date opens the news editor on a finished draft: the appointment's name, the evening being announced and the details it shows at a glance, so a weekly date stops being typed out again in a second screen. An appointment only some members may know about produces an entry only those members can read, which reaches neither partner stations nor the public page until somebody lifts that on purpose.
- **An inventory can be split without the equipment losing its history.** Where one inventory turns out to hold two different things, its pieces can now be moved into another inventory of the same station under Inventory, keeping their number, who has them and everywhere they have been. Until now the only way was to delete them and write them down again, which threw all of that away.
- **A custom field can belong to one kind of thing or to one single piece.** A field used to hang on the whole inventory, which is why a mixed drawer had none worth adding: a call sign is nonsense on the charging station standing beside the radios. A field can now be written for one Art or for one piece alone, and the values still belong to each piece separately.
- **A procedure starts from who is coming.** The same menu in the sign-ups of an appointment now also prepares one shared procedure for the people holding a place on that evening, taking its steps from a template and its due date from the evening itself. Everybody on it works through the same steps together, it links back to the appointment, and pressing the entry again offers the procedure already there instead of a second one.
- **Borrowed equipment now sits where the rest of the equipment sits.** Gear a partner station lends you appears under Inventory the moment the handover is recorded, on a shelf of its own for everything belonging to somebody else, so it can go in a container, be handed to a member and be walked in a check like anything else. It is marked as the partner's, carries the day it goes back, and disappears again when the loan is recorded as returned.
- **A lent-out piece says which partner has it.** Equipment out on loan showed as being with a partner without naming which one, so answering "where is that radio" meant opening the lending request. The name now stands on the equipment itself.
- **Equipment can be given words that span the inventories.** A radio, its charging station and an antenna filed somewhere else can now carry the same word, which is something neither the inventory nor the kind of thing could say. Words are picked from the ones the station already uses rather than typed on each piece, a new one is written down only when the piece is saved, and the stock list gains a column that can be narrowed to one of them.
- **A word finds equipment at partner stations too.** Searching for one now also asks every partner that lends to the station, and two stations that use the same word find each other's gear even where one writes it in capitals and the other does not; each keeps its own spelling on screen. An association can recommend words to its stations, which stand beside what a station already calls things and never replace them.
- **The questions of an attendance sheet can be taken straight into an appointment.** Where an appointment names a sheet, its fields are now offered above the appointment's own questions, one at a time or all at once. They arrive with their name, their type and their settings, already tied to the field they came from, which is what makes the answer given at the appointment land on the sheet; a field already taken is not offered a second time. The same offer stands in the appointment templates.
- **Exchange requests can be narrowed down and put in order.** Above the list stand a search for the member and two tick lists, one of inventories and one of statuses, so several statuses can stand in the list together while the three still narrow one another and ticking nothing restricts nothing. It opens on the requests still running, can be ordered by member, inventory, status or date, the status along the steps it passes through rather than the alphabet, and the export takes exactly the rows the filters leave.
- **A request for a partner's gear opens on the days that were searched for.** The count beside a partner's inventory is what is free in the days asked about, so a form that started on no dates made somebody type the same two again and counted something else in the meantime. The days come across now, and changing them on the form counts again.
- **An empty search for a partner's gear says why it is empty.** The screen read the same whether no partner station shares anything with yours or whether everything shared is spoken for in the chosen period. It now says which of the two it is, and it never names the inventories a partner keeps back.
- **A claim on a found item can be taken back.** Whoever claimed something by mistake had no way back: the entry stayed theirs until somebody removed it altogether. Their own claims, and those they made for somebody in their care, can now be released, and whoever looks after the lost and found can release any of them.
- **A found item can be claimed for somebody in your care.** A parent collecting a glove for their child had to claim it under their own name. The dialog now asks who it is for, and the entry carries that person's name.
- **A picture can be added to a reported find afterwards.** An entry reported without a photo could never gain one. Anybody who may report a find can now attach a picture to an entry that has none.
- **A wiki folder or article can be moved somewhere else.** The menu beside an entry now offers Move, which puts it into any other folder of the station over as many levels as it takes, the top level included, and a folder takes everything inside it along. Links to a moved article keep working, only the trail above it reads differently.
- **A move says beforehand who will be able to see the entry.** Because the folder an entry lands in decides who reads it, the dialog names how far it reaches now and how far it would reach there, so an article does not appear on the public wiki or at every partner station without anybody meaning it to. A move into a folder that already holds a folder of that name, into the folder being moved, or one that would carry a share further than the folder above allows is turned down and says which of those it was.
- **A wiki delete says which pages carry the article.** A public page can put a wiki article on itself, and deleting the article used to leave a stand-in title standing there with nobody told. The dialog now names those pages before the delete, and says so more plainly when one of them is published.
- **A wiki article shows what points at it.** Below the further reading of an article there is now a second list naming the articles that link to it, which fills itself from the links that already exist. It is removed where it was written, and pages the reader may not open are left out of both lists rather than counted.
- **Picking further reading reaches the whole wiki.** The picker used to offer only the articles at the top level, matched on their title and description. It now searches every article of the station, body text included, and shows the folder each one sits in, so two articles of the same name can be told apart.
- **A notice about a comment opens on that comment.** Tapping a reply or a mention used to land at the top of the article, the wiki file or the appointment and leave the reader to find the comment in a long thread. It now scrolls to the comment and marks it, and says plainly when the comment is no longer there or cannot be read.

### Security

- **A waiting list entry behind its own link is no longer cached.** The page a family opens from the link in their mail carries a name, an address and where they stand on the list, and it was marked as freely cacheable for an hour, so any cache along the way could keep a copy. It is now stored nowhere, which also means the page shows what has just been answered instead of what it said an hour ago.

### Changes

- **A ticket is handed only to somebody who may work on its board.** The list to pick from offered every member of the station, the people a board keeps out included, so a ticket could land on a name that cannot open it. It now offers whoever may write on that board and whoever administers the boards, while a ticket already assigned keeps the name it carries even if that person later loses the right.
- **The first start now asks where to write.** A new installation used to be handed an administrator account under a made-up address that nothing could be delivered to, which quietly cost that account every password reset and every security notice. The account is now created with the user name `admin` and no address at all, and the first sign-in asks for a real one right after the new password; an address that cannot be written to is refused.
- **An instance that is already running asks the same thing once.** Whoever administers it and still carries the made-up address from an earlier first start is asked for a real one the next time they sign in, and reaches the application as soon as it is set.
- **An instance with no mail set up stops waiting for confirmations it cannot send.** A new account was left unverified, an address change never took effect and a station could not be deleted, each of them waiting for a link that was never written. Where no mail provider is configured, every such confirmation now counts as given and the thing happens straight away; a public demo is unaffected, and password links are untouched because they hand over a credential rather than confirm something already chosen.
- **Correcting an address nobody can read now takes one confirmation instead of two.** Changing an address used to ask the old address to release it and the new one to claim it, which could never finish when the old one was a made-up address with no reader. The new address alone is now asked in that case, and its confirmation settles it; where the old address does reach somebody, both are still asked.
- **One administrator can now put another one's address right.** Whoever administers the instance reaches any account's details, without having to be a member of that person's station first, which is what makes a mistyped address recoverable. Nobody writes their own address this way, however senior the account: that one still goes through a confirmation, because otherwise a stolen session would be enough to move an account to an address of its own.
- **An attendance expects only the groups its sheet names.** Whoever an appointment was not open to used to arrive on the attendance already marked off, which filled the sheet with people the evening never concerned. Whom an appointment is open to now has no say over who is expected, while a sign-up or a refusal still settles what stands beside a name.
- **Two of the first steps now ask you to look rather than to act.** Answering an appointment has become a short explanation of the two kinds, the ones you sign up for and the ones where you are simply expected, and it no longer ends in a sign-up nobody asked for. Going through your profile is offered even when nothing is missing, because a profile that looks complete is the one worth reading over.
- **Crowded button rows keep one button and a menu.** The attendance sheet, a wiki file, a question catalogue and a test sheet showed as many as seven buttons above the page at once, which on a phone filled the screen before the page began. Each now shows the one action it is opened for and keeps the rest, exports and deletion included, in a menu beside it.
- **Nothing reaches a partner station until somebody offers it.** Partner stations used to browse every inventory a station had. From this version a station offers nothing until it says so, on the inventory, on a kind of thing or on the single piece, so every station starts this version offering nothing at all.
- **The start page carries you back to where you were.** Opening it while signed in now leads straight to the area you last worked in, your station, your association or the administration. The Ember logo still opens the start page itself, as does `/?home` in the address bar.

### Fixes

- **A yearly appointment close to midnight was exported on the wrong day.** Which day of the year it repeats on was read off a different clock than every other date on the sheet, so an appointment near midnight was listed a day out from the one it is on. It is now read on the station's own clock, like the rest of the export.
- **A wiki search could come back short, or empty, while matching articles existed.** The search read only as many articles as it meant to show and then removed the ones the reader may not open, so anything restricted at the top of the list ate the places of readable articles behind it. It now reads well beyond what it shows and counts to the page afterwards, on the member search, the public wiki and the search a partner station asks of you alike.
- **A change to a ticket made while an earlier one was still saving was thrown away.** Leaving one field and going straight to another sent the first and dropped the second, with nothing on screen to say so, because the two are one save and the second was taken for a double click. The later change now goes out as soon as the first has finished.
- **A member standing on an attendance sheet with no entry could not be marked.** Anybody who joined a group after the sheet was opened stood there saying there was no entry, with nothing to press, and the only way to give them one was hidden in a menu. The same buttons now stand on that row and write the entry on the first press, and nobody is offered for an evening before the day they joined the station.
- **Members without a login carried a made-up address.** Entering somebody who is not meant to sign in, a child being the usual case, wrote an address for them anyway, built out of their name and ending in `.local`. It stood in the member list and in every export looking like somewhere a letter could go, and nothing could ever be delivered to it. Such a member now has no address at all, which is what the list shows, and whatever concerns them goes to the guardians who answer for them.
- **A guardian entered beside a member could not sign in.** Adding a new guardian from the member's own page, or from the guardian step while entering somebody, wrote that person down as an ordinary member, and an ordinary member may not sign in: they were created for a job and then locked out of it. Whoever is entered as a guardian is now recorded as one, which is what carries the right to sign in and to answer for the people in their care.
- **Somebody put in charge of a member could not act for them.** Being allowed to answer for the people in your care came with the guardian member kind and with nothing else, so a helper or a station manager who was handed a child kept their own kind and never gained it, and there was no way to hand it over either, because the list of grants deliberately does not offer it. It now follows from having somebody in your care, and it ends with the last person in it unless the member kind carries it anyway.
- **A quick check offered a swap for a piece that was already on its way.** A piece can only be on one movement at a time, so the swap was turned down after it had been filled in and asked for, with nothing beforehand saying why. The walk now says what is running on such a piece and offers the swap again once that is finished.
- **Equipment reported missing came back into stock the moment the record was put right.** Where somebody had said they could not find a piece and a check afterwards put that record right, the piece was quietly taken off the member and laid back on the shelf, so the loss was gone and the station counted a jacket nobody could find among the ones it could hand out. A piece reported missing now stays missing when it leaves a member's record, keeps the note that came with the report, and goes to its store only when somebody says it has turned up.
- **Equipment the association had taken back still lay in the station's inventory.** Where a check put a record right, a piece belonging to the body above the station went home but stayed in the station's stock list and in the count beside the inventory, so the shelf read as fuller than it was and the same piece appeared to be in two places. Both now ask who owns a piece before counting it as being here, which is the rule the availability figures already followed.
- **An answer given for two children could fail for one of them without a word.** Where somebody answered for a household at once and only part of it went through, the message about the person it failed for was wiped by the answer that followed, so the dialog closed and everybody looked signed up. What went wrong now stays on screen until the next answer is given.
- **A check could not be finished where somebody was short of two of the same thing.** Where a member should have had two of something and had neither, saying so about both places at once was refused and the check stayed open. Both gaps can now be recorded.
- **A request for four of something could only ever be answered with one.** The lending station set a piece aside for a line, and each further piece overwrote the one before, so a line asking for four came back with a single radio however many were picked. A line now records every piece set aside for it, and the count on the inventory overview follows.
- **The attendance count of a trial period stood at zero however often somebody came.** A waiting list shows how many evenings a trial member has been to against the number the station asks for, and nothing ever raised that number, so the measure it was set up for never worked. Being marked present at an evening now counts towards it; reaching the number still changes nothing on its own, because taking somebody on stays a decision the station makes.
- **Deleting a wiki folder left its uploads taking up storage.** The folder and everything in it disappeared from the wiki, but the uploaded files behind the articles stayed in the station's storage where nothing would ever look for them again, so the room used never went back down. Clearing a folder out now takes those files with it.
- **Narrowing a shared news entry did not withdraw it.** Sharing with partner stations and keeping an entry to a few groups were decided apart, so an entry narrowed after it had been shared carried on travelling. What a partner is offered is now checked against the entry's own audience, the same way an appointment already was.
- **Gear belonging to the body above the station could be lent to a partner.** A station only holds such gear, and lending it on put it somewhere its owner never agreed to and cannot look. Only what a station owns itself is now offered, suggested and handed over, while a body running a station of its own still lends its own gear freely.
- **Turning lending off for a partner did not stop them asking.** The setting was there to be switched and then went unread, so a partner kept browsing the whole inventory and kept sending requests. Lending now follows it the same way shared wikis, quizzes and boards already do.
- **A request could name gear the asked station does not keep.** The inventory and the piece a request names were taken as given, so approving one could set aside something standing on another station's shelf. What is set aside is now checked against the lending station's own stock first.
- **A piece already out with a partner could be promised to a second one.** Approving a request that asked for one particular piece set that piece aside without asking where it was, so a radio already lent out, on its way somewhere or missing was promised all over again. Only what the station can actually put its hands on over the requested days is now set aside.
- **Deleting an association's group of stations could fail without saying why.** Where a stock requirement counted at that group, the delete broke off with a bare error instead of the plain sentence the same screen gives for questions and switched-off modules. It now names what is in the way.
- **A due date on a procedure was thrown away.** The date was picked and saved, and the whole save was refused without a word, so the procedure ended up with no due date and never counted as overdue. A date now arrives as picked, and one already set shows in the field when the procedure is edited.
- **A notice about a procedure led nowhere near it.** Being put on one, a step being ticked, and the procedure being closed or opened again all sent a notice whose link landed on the dashboard, leaving the reader to find the procedure themselves. Every one of them now opens the procedure it is about.
- **A page that walks you through putting your notifications on your phone.** Until now the help named a handful of reader apps to choose from; there is now one route told to the end, with Feeder on Android and NetNewsWire on iPhone. It also says plainly why it is worth doing: a notification left inside Ember waits until you next open Ember.
- **Checking an attendance reaches everybody the sheet expects.** It walked only the names something had already been recorded against, so anybody who joined a group after the sheet was opened was passed over and, where that was everybody, the button was not offered at all. Filling the sheet in from its appointment now puts such a member on it as well.
- **An answer given on an appointment still reaches the sheet afterwards.** Filling an attendance in from its appointment takes over the answers to the questions tied to the sheet's own fields, so an answer entered after the sheet was opened no longer stays behind; a field the sheet already answers is left as it is.
- **Dates and times appeared raw in a number of places.** A date read as 2026-10-12 rather than as the 12.10.2026 it is: on the sign-ups of an appointment, on the dashboard, in the break periods of the appointment planner, in the attendance report and in the answer to a date or time question. All of them are now written the way the rest of the screens write them.
- **An appointment late in the evening was dated a day early.** Its page took the day from the clock in London and the time from your own, so an appointment at half past midnight was written over the evening before. The day and the time are now read off one and the same moment, and the same correction reaches the calendar, the dashboard and the deadlines that are only a day.
- **A weekly appointment sent you a week forward on the day it takes place.** Opening one on its own day showed next week's date, because what had already happened was judged against the very first evening of the series rather than against today's. Today counts now as long as today's evening is still ahead.
- **The times of a form, a test and a waiting list entry moved every time they were saved.** The start and the end were offered for editing on the London clock rather than yours, so they were already wrong when the editor opened and moved by the same difference again on every save. They now open and save on your own clock.
- **The exchange raised during a quick check asks whether the piece was handed over.** The answer decides whether the exchange stands as announced or with the old piece already back, and the check moves on to the next piece either way instead of offering the same one again.
- **Two of the same piece are counted off during an inventory check.** Where somebody is owed two shirts, each row reads 1/2 and 2/2, in the list and in the quick check alike, so it is clear which of them is being marked.
- **An inventory check can be saved before every piece has been marked.** Only what was actually marked is recorded, and a piece nobody looked at keeps what the last check said about it.
- **An attendance made from an appointment could arrive with nobody on it.** Where the appointment answered one of the sheet's own questions, making the attendance broke off halfway: the sheet opened without a single name, and there was nothing to check off. Both the answer and the expected members now arrive.
- **The guided first steps pointed off the edge of the screen on a phone.** The navigation is present at every width and merely slides out of sight on a narrow one, so the ring was drawn faithfully at a place beyond the left edge and the reader saw nothing at all. It now points at the menu button first, in a dashed ring that says this is the way rather than the destination, and moves on to what it was after once the menu is open.
- **Member names on the exchange list were written in white whatever the page had behind them.** In the light theme that left them all but invisible. A name nobody gave a colour now reads in the same colour as the rest of the page, and one a station did give a colour keeps it.
- **A notification could outlive the thing it was about.** Deleting a news entry, an appointment or a form left every notice about it standing in the feed, and tapping one of them led to a page that was no longer there. Those notices are now taken away with it, read or unread, while notices about anything else are left alone.
- **Being mentioned in a comment on a ticket led nowhere.** The notice named the ticket by a number the board pages do not answer to, so pressing it left the reader where they were. It now opens the ticket, at the comment that mentioned them.
- **A deleted comment left its wording standing in the notices quoting it.** Removing a comment took the comment but not the notices about it, so the excerpt they carry stayed readable to everybody who had not opened them yet. Those notices now go with the comment, while the notices about the other comments of the same page stay.
- **The coloured labels were written in white letters whatever colour they sat on.** Every row of the exchange list wears one, and on the pale colours they were barely readable, in the light theme worst of all. They now take dark or light letters from the colour actually behind them, and answer again the moment the theme is switched.
- **Some charts in the administration kept the colours of the theme they were first drawn in.** Their axis labels did not follow a switch between the light and the dark theme and could end up hard to read, and they now change with it.
- **A first step stayed open after it had been walked to the end.** Looking up where absences are recorded, opening an article, trying a training: each of these ended with Ember saying the task was not settled yet and suggesting the reader check whether their entry had saved, two steps after telling them there was nothing to enter. Walking such a step now settles it, while anything Ember reads from the data is unchanged.
- **The step about trying a training offered to jump there instead of showing the way.** The point of that step is to show where training lives, and it skipped its own purpose whenever the group in the navigation was folded away. It now points at the group, as the other steps already did.
- **Four kinds of notification reached a feed reader under their internal name.** A reminder that a sign-up is about to close, a piece the cluster has sent on its way, a piece reported missing and a movement called off all arrived titled in capital letters rather than in a sentence. All four are now titled and filed in German and English, like every other kind of notification.
- **A question asking for a member showed a number instead of the name.** Where an appointment asks who drives or who supervises, the notification body and the subscribed calendar entry listed the answer as an internal number, which named nobody. Both now write out the members the question holds.
- **Somebody who had set their password still counted as not set up.** The member list waited for a first sign-in before dropping the hourglass beside a name, so people who had chosen their password and gone no further were chased with another setup mail. Choosing a password is now what settles the account, and only a password an administrator laid down still counts as outstanding.
- **A code for connecting two stations was refused as having expired.** Such a code never runs out, so whatever really stood in the way, a connection that already existed, a request still waiting to be answered, or a code made on another Ember instance, was reported as a deadline that does not exist. The refusal now says which of them it is, and a station that had already asked to connect can use the code it is then handed instead of being turned away by its own unanswered request.
- **The window asking for your second factor opened behind the window that needed it.** Connecting to a partner station asks for the code from your authenticator, and that window came up underneath the one it was raised from, where it could neither be read nor typed into. Windows now stand in the order they were opened, so the one opened last is in front.
- **A photo taken on a phone was refused when reporting a find.** Cameras write far more than the five megabytes allowed, in formats the server does not keep, and the refusal reached the screen as a bare error saying nothing. Pictures are now made smaller and rewritten in the browser before they leave the device, for a found item, a profile picture and a quiz question alike, and anything still refused is reported in the words the server used.
- **A picture that failed to upload could file the same find twice.** The dialog stayed open with everything still filled in while the entry had in fact been saved, so pressing the button again wrote a second entry and left the first standing without its picture. The saved entry is now remembered: pressing again sends only the picture, and the dialog says the entry is already safe.
- **A handed-out find left its picture behind.** Marking an item as handed over removed the entry but kept its picture in storage for good, counting against the station's quota, where deleting the entry had always removed both. Handing over and deleting now clear everything belonging to the item, its notices included.
- **Claiming a find did not take back the notice announcing it.** Everybody kept an unread notice about an item that was already spoken for, and where nothing had been written about the item the withdrawal could not tell one entry from another. A withdrawal now names the entry it is about.
- **Whoever runs the station was never told a find had been claimed.** The notice went only to members with that one right written beside their name, so a station administrator, who may do everything in the lost and found, never received one. A wider right that carries the narrower one now counts, wherever a notice goes to the people who look after something.
- **A find belonging to another station could be reached through its number.** Claiming one and giving one a picture did not check whose station it was, unlike opening or deleting it. Both now answer `404` for an item that is not the station's own.
- **A card stayed empty where a picture could not be shown.** An entry whose picture failed to load left a blank space rather than the placeholder an entry without a picture gets. It now shows a placeholder saying the picture is unavailable.
- **Two lines of small print could arrive as one run-on sentence.** In the dialog that loads the shipped legal sections and in the help article about importing a question catalogue, a short line and the one meant to follow it were printed with nothing at all between them, not even a space. Each now stands on a line of its own.

## v26.13.12

### New Features

- **An exchange can be set to the right status by hand.** Whoever manages exchanges can put one where it belongs, forwards or backwards, giving a reason that the exchange's history keeps beside their name. It exists for exchanges that ended up in the wrong place and could not be moved back, and it moves the gear to match the status rather than only relabelling the row; nobody is notified about a correction.

### Security

- **Mail credentials were written into the application log in plain text.** The whole configuration is recorded once when Ember starts, and the mail password, the API key and the two webhook secrets were spelled out in it; that log is kept in the database and can be read from the administration pages. They are now reported only as set or not set. Treat any mail password, API key or webhook secret this instance has used as compromised and replace it.
- **The container printed every setting it was given, secrets included, each time it started.** The database password, the token pepper, the mail credentials, the storage encryption key and the second-factor key all appeared in the container log, and an instance that cannot reach its database restarts until it can, filling the log with copies of them. Those logs are what gets pasted into a bug report. Nothing is printed there now. Treat any of these values that an affected instance has used as compromised and replace them.
- **Searching the wiki found articles the reader was not allowed to open.** Anybody who could sign in got the title, the description and an excerpt around the matching words of every article of their station, including the ones kept for the leadership or for a single group, and the same held for the articles a partner station had not shared. A search now answers only what the reader may actually open, and a partner is answered only what the station shares with it.

### Fixes

- **Naming a new manager for a station left the old one in charge.** The address given was set up and granted full administrator rights, but the field kept showing the previous manager and the station itself never changed hands, so the new manager could neither pass it on nor take it into an association. Naming a manager now hands the station over, while the previous one keeps their rights and their membership.
- **A station could not be handed to anybody, however many managers it had.** The list of people to hand it to was built from a role that does not exist, so it came back empty and the page said there was nobody, even where the station had two managers. It now offers every manager but the current owner, and where the list cannot be read at all it says so rather than reading as an empty station.
- **Naming a station's manager could fail with nothing but a server error.** Where the address given already belonged to somebody, the page answered with a fault and no explanation, so there was nothing to do but press the button again. The refusal now says that the address is taken, and it says it wherever an account is handed out rather than only on the pages that remembered to ask.
- **Calling off an exchange made it look as though it had been completed.** An exchange that was called off, or refused by the owner, jumped from wherever it stood to Done, so pressing the button that stops one looked exactly like pressing the one that finishes it. Such an exchange now says Cancelled or Declined, drops out of the lists of open exchanges, and no longer offers to be advanced.
- **The same piece of gear could be sent out on two exchanges at once.** Because an exchange reads where it stands from where the piece actually is, the two then moved each other: a step taken on one made the other appear to advance on its own. Raising a second movement for a piece that is already on its way is now refused, naming the one that has it.

## v26.13.11

### New Features

- **Sign in with a passkey.** A passkey signs you in without a password: your device asks for your fingerprint, your face or its PIN, and that is it. Your password keeps working exactly as before until you switch it off yourself under Account → Security.
- **An instance can go fully passwordless.** New accounts are then created without any password, and invitations, self-registration and the very first start hand out a passkey instead. That step refuses to be chosen until a test mail has proven the instance can deliver one, because for every member with an address the mail is the way back in.

### Security

- **Sensitive actions now always ask for a fresh proof.** Accounts without a second factor used to pass these checks without being asked anything; every account is now asked for whatever it can give: the second factor, the passkey, or the password where nothing else exists. Signing in with a password counts as that proof for the next few minutes, so the everyday flows ask nothing extra.
- **A member editor could reset or re-address an administrator.** Whoever may edit members could trigger a password reset for an instance administrator in their own station and even move that administrator's mail address, which together opened a takeover path. Both actions now refuse administrators as targets and stand behind the fresh-proof check.

### Changes

- **New operator setting `auth.passkeys.mode`.** Five steps from off to fully passwordless, optional by default: nothing changes on an upgraded instance until an operator moves it under Admin → Settings → Security. Lowering it below the step that offers passkeys at sign-in is refused while any account depends on one.
- **The WebAuthn settings moved to `auth.webauthn`.** Passkeys and security keys share them now, and the old place under `auth.twoFactor.webauthn` is still read for one release. The resident-key switch is gone: a passkey always requires one and a security key never does.
- **A console rescue for a locked-out administrator.** Setting `auth.passkeys.printAdminEnrollmentLink` prints a one-time passkey link into the log at the next start and kills the one before it. The link lives an hour and dies on use.
- **An attendance expects only the groups its sheet names.** Whoever an appointment was not open to used to arrive on the attendance already marked off, which filled the sheet with people the evening never concerned. Whom an appointment is open to now has no say over who is expected, while a sign-up or a refusal still settles what stands beside a name.
- **Two of the first steps now ask you to look rather than to act.** Answering an appointment has become a short explanation of the two kinds, the ones you sign up for and the ones where you are simply expected, and it no longer ends in a sign-up nobody asked for. Going through your profile is offered even when nothing is missing, because a profile that looks complete is the one worth reading over.

### Improvements

- **An appointment now says who may answer it.** Where more people may see an appointment than may answer it, the upcoming list spells the answering audience out ("Registration only for: ..."), so the missing button reads as intended rather than as a bug.
- **The dashboard shows each appointment's category.** Every appointment tile on the dashboard, in the upcoming list, the registrations and the answers still owed, now carries the same coloured category badge the appointment pages show.
- **A new device can be freed by one that is already signed in.** The login screen offers it for a device that holds no passkey yet: it shows a short code, and entering that code under Account → Security on a signed-in device lets the new one create its own passkey and sign in with it.
- **The operator sees where passkeys stand.** Under Admin → Settings → Security three figures show who holds a working passkey, who still holds a password and who cannot move yet, and a report before the passwordless switch counts who it would leave behind.
- **A page that walks you through putting your notifications on your phone.** Until now the help named a handful of reader apps to choose from; there is now one route told to the end, with Feeder on Android and NetNewsWire on iPhone. It also says plainly why it is worth doing: a notification left inside Ember waits until you next open Ember.
- **The questions of an attendance sheet can be taken straight into an appointment.** Where an appointment names a sheet, its fields are now offered above the appointment's own questions, one at a time or all at once. They arrive with their name, their type and their settings, already tied to the field they came from, which is what makes the answer given at the appointment land on the sheet; a field already taken is not offered a second time. The same offer stands in the appointment templates.
- **Checking an attendance reaches everybody the sheet expects.** It walked only the names something had already been recorded against, so anybody who joined a group after the sheet was opened was passed over and, where that was everybody, the button was not offered at all. Filling the sheet in from its appointment now puts such a member on it as well.
- **An answer given on an appointment still reaches the sheet afterwards.** Filling an attendance in from its appointment takes over the answers to the questions tied to the sheet's own fields, so an answer entered after the sheet was opened no longer stays behind; a field the sheet already answers is left as it is.
- **The exchange raised during a quick check asks whether the piece was handed over.** The answer decides whether the exchange stands as announced or with the old piece already back, and the check moves on to the next piece either way instead of offering the same one again.
- **Two of the same piece are counted off during an inventory check.** Where somebody is owed two shirts, each row reads 1/2 and 2/2, in the list and in the quick check alike, so it is clear which of them is being marked.
- **An inventory check can be saved before every piece has been marked.** Only what was actually marked is recorded, and a piece nobody looked at keeps what the last check said about it.

### Fixes

- **An attendance made from an appointment could arrive with nobody on it.** Where the appointment answered one of the sheet's own questions, making the attendance broke off halfway: the sheet opened without a single name, and there was nothing to check off. Both the answer and the expected members now arrive.
- **The guided first steps pointed off the edge of the screen on a phone.** The navigation is present at every width and merely slides out of sight on a narrow one, so the ring was drawn faithfully at a place beyond the left edge and the reader saw nothing at all. It now points at the menu button first, in a dashed ring that says this is the way rather than the destination, and moves on to what it was after once the menu is open.
- **A first step stayed open after it had been walked to the end.** Looking up where absences are recorded, opening an article, trying a training: each of these ended with Ember saying the task was not settled yet and suggesting the reader check whether their entry had saved, two steps after telling them there was nothing to enter. Walking such a step now settles it, while anything Ember reads from the data is unchanged.
- **The step about trying a training offered to jump there instead of showing the way.** The point of that step is to show where training lives, and it skipped its own purpose whenever the group in the navigation was folded away. It now points at the group, as the other steps already did.
- **Four kinds of notification reached a feed reader under their internal name.** A reminder that a sign-up is about to close, a piece the cluster has sent on its way, a piece reported missing and a movement called off all arrived titled in capital letters rather than in a sentence. All four are now titled and filed in German and English, like every other kind of notification.
- **A question asking for a member showed a number instead of the name.** Where an appointment asks who drives or who supervises, the notification body and the subscribed calendar entry listed the answer as an internal number, which named nobody. Both now write out the members the question holds.
- **The waiting-list confirmation link led to an empty page.** Registering through a station's public waiting list sends a mail asking to confirm the address, but the button in that mail opened a page that does not exist, so the registration could never be completed. The button now opens the confirmation page.
- **Somebody who had set their password still counted as not set up.** The member list waited for a first sign-in before dropping the hourglass beside a name, so people who had chosen their password and gone no further were chased with another setup mail. Choosing a password is now what settles the account, and only a password an administrator laid down still counts as outstanding.

## v26.13.10

### New Features

- **The help centre carries the explanatory videos.** Under Basics there is now a page that plays the whole series in order, one video per topic, from the invitation through to the parts the team and the leadership use. It runs on YouTube's cookie-free address, so nothing is stored on the reader's device until they actually play something.

### Changes

- **Forms are now called surveys.** The word made a two-question feedback round sound like paperwork, which is the opposite of what it is for. Everything under `/station/forms` reads as a survey now, and the address, the questions and the answers already given are untouched; the contact forms on a station's public page keep their name, because that is what they are.

### Improvements

- **Setting a password from a link signs you straight in.** An invitation ended at the sign-in form, where the password just chosen had to be typed again, and a reset did the same. Choosing it proves what typing it would prove, so the link now leads into the account rather than back to the front door.
- **Whoever runs an appointment can correct an answer to its questions.** The answers were the member's alone to change, although the person planning from them is the one reading them, so a shirt size typed wrong meant chasing the member while the order was going out. Anybody who may edit the appointment can now put an answer right from the list of sign-ups, and the member's own answers stay theirs to change as before.

### Security

- **A password set from a link still asks for the second factor.** Signing in from the link would otherwise have turned an account guarded by an authenticator into one guarded by a mailbox. Where a second factor is set up it is asked for exactly as at the sign-in form, and every remembered device is revoked when the password changes, so none can vouch for the factor either.

### Fixes

- **An appointment nobody signs up for did not show who had signed off.** Everybody is expected at such an appointment and the only answer anybody gives is a refusal, but its page had no second tab at all, so the refusals could be given and never read. The page now carries an Attendance tab listing who is not coming.
- **A question asking for a member could not be answered properly.** Where an appointment asks which member is driving or who brings the trailer, the window that answers for a whole household offered a plain text box instead of the list of members, so what was stored was the text somebody typed and every list read it back as a stray number. That window now offers the same picker as the one used elsewhere, and it shows the starting value a question was given instead of leaving the field empty.
- **A question put to a group was never counted as missing.** Somebody in the instructors' group could leave an answer the instructors are required to give empty and still be told their profile was complete, so the gap reached neither the task list, nor the number beside it, nor the reminder on the dashboard. What counts as missing is now read off the same list the profile screen shows, so anything asked of somebody is asked of them everywhere.

## v26.13.9

### New Features

- **A station can see who subscribes to its calendar and notifications.** Members set up their own subscription in their profile, and until now nobody at the station could tell whether anybody used one. A new Monitor entry lists who has set one up, since when, and when a calendar or reader last fetched it, so a subscription nothing has touched in a week is visible as such. The key itself is never shown, and only the member can withdraw it.

### Changes

- **Narrowing an appointment now decides who may sign up, not who may see it.** An appointment meant for one group used to vanish from everybody else's calendar, so a Tuesday with a drill on it looked like a Tuesday with nothing on it. Such an appointment now stays in everyone's calendar and simply cannot be answered by anybody outside the group, which also means appointments that were narrowed before this version become visible to the whole station.
- **Hiding an appointment is a setting of its own.** Where an appointment really should not be known about, a second audience under Restrictions decides who may see it at all; for everybody else it is absent from the calendar, the search, the subscribed calendar and every notification. Only these carry the lock in the lists, and they can be neither published on the station's page nor shared with partner stations. Appointment templates carry both audiences, so a series does not have to be set up again on every date.
- **An appointment nobody signed up for leaves the calendar when the closing date passes.** A subscribed calendar kept showing an appointment that asks to be signed up for even where the answer was still outstanding after the closing date, which reads as a place held. An answer not given by then counts the same as a refusal, so only a place actually taken stays in the calendar. While the closing date is still ahead, an outstanding answer keeps the appointment where it is.
- **A procurement now belongs to the gap it fills, not to a lost piece.** Marking something lost offered to order a replacement, although what is missing from a member and what the store has to buy are two different questions, and a piece that was never handed out got no offer at all. The offer now stands at the empty place in the stock-taking, where nothing in the store fits, and marking a piece lost only records that it is gone.
- **The account opens on the profile.** Following the settings entry landed on the appearance settings, although the profile is what the account's own sidebar lists first and what most people go there for. It now opens on the profile, and appearance is the click below it, where it always was.
- **Traffic, the page statistics and the storage overview have moved to Monitor.** They sat under Manage, between the things a station sets up once, although looking in on them is something one does regularly. All three now stand under a Monitor section of their own at `/station/monitoring`, together with the new feed list. The old addresses are gone; the sidebar leads to the new ones. Setting up where the files are kept stays under Manage, because that is something one configures rather than watches.

### Improvements

- **The list of upcoming appointments leads with when they are.** The date and the time now stand above the name rather than trailing behind it, because a list of appointments is read by date first. An appointment that asks to be signed up for also says so on the line, which until now only the dashboard did.
- **A note can be written during the quick stock-taking.** The walk that shows one piece at a time took a decision and nothing else, so anything worth saying about a piece had to wait for the long list or go unsaid. Every piece now has a line for a note on it, the same one the list offers and the same one the finished stock-taking shows.
- **An exchange raised during a stock-taking asks why in words.** Two buttons stood side by side for the two common reasons and left nowhere to put a third, so anything else was raised as one of them or not at all. There is now one exchange button, and the window behind it offers too small, damaged, or a reason written out, with the size it suggests still open to correction.
- **An attendance sheet starts with the times already on it.** Somebody who was there from beginning to end had two empty boxes beside their name, and typing the same two times out once per member is work that says nothing. Every line now shows the times of the attendance itself, faintly, and only a time somebody corrects is written down.
- **A member's page says what they are still missing.** The equipment tab listed what somebody had been given and said nothing about what they were owed, so finding a gap meant starting a stock-taking. It now names every requirement that is not covered, and offers either a free piece from the store or a new one written down on the spot, asking the size where the store keeps sizes.
- **Handing gear out offers a search instead of one long list.** The two dialogs that give a piece to somebody listed every member of the station in whatever order they arrived. They now use the same picker as everywhere else, with a name search and a filter by kind of member, and every such picker is in alphabetical order.
- **The member list says who a setup mail actually goes to.** A member with no address of their own is written to through their guardians, so the offer to send stood beside an address that looks undeliverable and read as a mistake. The button now says where the mail lands, and where nobody at all can be reached the hourglass beside the name explains that too, and what to do about it.
- **The link that sets up a new account now lasts a month.** It had the same three days as an administrator's password reset, so an invitation sent before a holiday was dead before anybody read it. It has its own setting, `auth.setupTokenDays`, which starts at 30 days and is never allowed past that: it is still a link in a mailbox. The self-service reset link is untouched and stays short.

### Security

- **A subscribed calendar handed out appointments the subscriber was never meant to see.** The personal calendar feed carried every appointment of the station, restrictions included, with its name and description. It now carries only what the household may see.
- **An appointment could reach the public page through its category.** Where a category is public, the appointments in it inherit that, and no restriction was consulted on the way out, so a narrowed appointment could end up readable by anyone on the internet. An appointment whose visibility is restricted is now never public, whatever the category says.

### Fixes

- **An expired setup link ended in a form and a shrug.** Following one that had run out showed the password form, took a password twice, and only then said the link was invalid. It now explains itself before anything is typed: that the link has run out, that the account is still there, and that the station's administration can send a new mail. A reset link explains the same and offers to send itself again.
- **An attendance handed its hours to people who were not there.** The exported document and the report filled the session's start and end into the two time columns of every member, so somebody marked absent read as having stayed the whole evening. Only a member who was actually there is given those times now, and the hours that were counted were right throughout.
- **Two kinds of notification arrived without their wording.** A reminder that a registration is about to close, and word that a movement was called off, reached the subscribed feed as their bare details strung together with dashes, because no sentence had ever been written for them. Both now read as sentences, in German and in English.

## v26.13.8

### Improvements

- **An appointment can be answered from its own page.** Signing up, refusing and taking either back stood only in the list of what is coming up, so anybody who had opened the appointment itself had to go back to answer it. The same answer, with the same questions where the appointment asks any, now stands on the page too.
- **A dialog can be answered from the keyboard.** Opening one puts the cursor straight on the button that confirms it, so the enter key is enough. Inside a text field, where the enter key belongs to the field, holding shift with it confirms the dialog instead.
- **Holding shift skips the safety question.** Clearing out a row after row means answering the same question over and over, which teaches nobody to read it. Holding shift while pressing delete, or any other action that asks first, carries it out at once.
- **The menu of a row is no longer cut off by the list it sits in.** On a wide table the menu opened inside the scrolling area and was clipped at its edge, so reading one's own menu meant scrolling sideways. It now lies over the page, opens upwards where there is no room below, and stays inside the window.

### Fixes

- **A question asked of one group still reached nobody.** The last version put such a question on the member's page in the editing screen, but the reader's own profile worked the rule out for itself and threw away everything of group scope, so somebody in the instructors' group was never shown what the instructors are asked. The profile now asks which questions apply to it rather than deciding again. A manager is also shown the questions put to the team, which is what a complete profile already expected of them.
- **A member's name could not be corrected.** The editing screen guessed the two halves by splitting the whole name at the first space, so somebody stored as "Millie Jo" and "Harnack" was offered a surname of "Jo Harnack". Correcting it saved the right thing and the next visit showed the guess again, which read as a change that had not been kept.
- **The totals under an appointment counted people who are not coming.** An answer stays on file after the place it was given with is gone, so somebody turned away or who called off still counted towards the catering. Only people with a place are counted now, which is the same set the appointment already uses to decide whether it takes place.

## v26.13.7

### Improvements

- **A piece with nothing to write down can still be taken into stock.** Where an inventory keeps no sizes and no fields of its own, and the gear carries no number, a line of the stock-taking table had nothing in it and was passed over. A tick in the first column now takes that piece anyway and hands it to the member on its line.

### Fixes

- **Signing in could leave the button turning until the browser gave up on the page.** Where the terms had changed and the session had been idle for an hour, two checks sent each other back and forth without end, so the page froze even though the sign-in itself had worked and a reload showed it. Each of the two now lets the other's page through.
- **A question asked of one group reached nobody.** A profile field set up for a group was stored and listed in the configuration, but never appeared on the profile of the members of that group. It now stands on their profile beside the questions their kind of member is asked.
- **The type of a date-of-birth field was shown as empty.** A station may ask for a date of birth once per kind of member, but the configuration only ever looked at the first of them, so opening any other offered every type except the one it already had. Each tab now reads the date of birth of the members it is about.
- **After an update the footer kept naming the previous version.** The answer that carries it was held in the browser for an hour, so a fresh version looked as though it had not arrived until the hour was out. It is now checked on every visit, which costs nothing on the days nothing changed.

## v26.13.6

### Security

- **The body of a news entry is now written by the server.** What a browser sent as formatted markup was stored and served back to every reader unchecked, so anybody able to reach the interface directly could have put arbitrary markup into an entry. The formatted body is rendered from the text of the entry and cleaned on the server, and what a browser sends is no longer read at all.

### Improvements

- **The stock-taking table can be put in either order of name.** The member column now offers first name and surname, and a second press on the same one turns the order round. The table then lies in the order of whatever list is on the desk beside it.

### Fixes

- **The list of upcoming appointments was not in date order.** Every appointment running over more than one day was pulled to the top, so one months away stood above tomorrow's drill. The list now reads from the nearest date to the furthest, and several on the same day in the order of the clock.
- **Formatted text was shown without any of its formatting.** Lists lost their bullets, headings read like ordinary text and paragraphs ran together, so a news entry written with a list arrived as a wall of words. Every place that shows written text now reads as it was written: news entries, ticket descriptions, appointment details, help articles and the public calendar.
- **The member list still offered to send a setup mail that could not arrive.** Somebody entered without an address carries one that was made up for them, and the button beside their name was offered all the same, producing an error when pressed. It now appears only where the mail would reach the member or one of their guardians, and the note beside it says when the current link runs out.

## v26.13.5

### New Features

- **A whole inventory is written down in one pass.** Gear the station has long owned no longer has to be entered one window at a time: a new page opens a table with a row per member, chosen by kind of member, by group or all of them, and one save writes every piece and hands each to the member on its line. A size picked once fills every row that has none, a number is optional, and a row left empty is passed over.
- **A gear check can put right what it finds.** Where a member turns out to be holding something other than what is written down, a correction button opens a window that records what they really have: a free piece from the station's own store, or a new one with its size, number and the inventory's own fields. Nothing changes hands, because the gear is already in the right ones, and the piece coming off the record goes back to whoever owns it.

### Improvements

- **A new container is named after what it is.** Choosing the kind of a container fills an empty name with that kind, so a shelf is called "Regal" without typing the word twice. A name already written is left alone.

### Changes

- **A gear check no longer offers to change a piece's size.** The two loose fields on every item, one to swap in another piece and one to make a new piece in another size, are replaced by the correction window. A piece with the wrong size is the wrong piece, so it is replaced rather than resized.

### Fixes

- **Changing a member's email address did nothing.** Typing a new address on the member's page and saving only sent out confirmation links, one of them to the address being replaced, so a wrong or dead address could never be put right. Somebody with the right to edit members now sets the address directly, which signs that member out everywhere and tells both addresses.
- **Creating a replacement piece during a gear check did nothing.** On an inventory that holds the association's gear the new piece was always made as the station's own, which such an inventory refuses, so the button only produced an error. A piece made during a check now belongs to whoever the inventory belongs to.

## v26.13.4

### New Features

- **A repeating appointment can be given an end.** A series now either runs without an end as before, stops on a day you name, or stops after a number of times counted from its first date. After the last one it is gone from the calendar, the reminders and the subscribed calendar file, instead of having to be deleted on the day. An appointment shared with partner stations carries its end to them as well.

### Improvements

- **A question in an event template can start with an answer.** Every question of a template takes a standard value, and an appointment made from the template opens with it already filled in, where it can still be changed. A weekly drill whose meeting point is the same every time is written down once instead of on every date.
- **Picking somebody now shows faces rather than a list of names.** Entering a member on an appointment or on an attendance sheet offers a proper list with their picture and their name, the way a group shows its members, instead of a dropdown of every name in the station. It opens as soon as anything is typed and otherwise waits behind an arrow, so it does not push the page around, and picking somebody enters them straight away.
- **Editing a chain of steps no longer reloads the page around it.** Saving, adding, retiring or moving a step now updates only the chain it was about, so everything else stays open and in place.
- **The dashboard says what you answered, and takes a refusal.** The list of upcoming appointments shows your answer where you gave one instead of the reminder that one is needed, and an appointment that expects everybody carries a small refusal button. Whoever answers for others is asked who the refusal is for.
- **The appointment list says what kind each appointment is.** A badge in the category's own colour stands beside the name, so a drill and an open day are told apart at a glance instead of by reading the description.
- **A sidebar group no longer names a half nobody can open.** Somebody who may neither write a test sheet nor sit one is shown the quiz entries on their own, without an empty tests heading above them, exactly as at a station that runs no tests. A member whose only entry under the inventory's management heading was the exchange now reaches it directly, at the same level as their own gear.
- **A chain says what is wrong with it in German, where the change was made.** What a chain is missing stands on the chain itself, and a refused change is explained there too instead of at the top of the page, in plain German rather than in English.

### Changes

- **The answers of a household stand one per line.** In the appointment list every person the reader answers for has a row of their own with their answer and a button to take it back, instead of all of them running across one line that wrapped wherever it ran out of room.
- **An appointment's page leads with what it is.** The category stands as a badge beside the name instead of as the first entry of the list below, beginning and end always sit side by side, and which attendance sheet the appointment writes into is shown only to those who may edit it.
- **Sharing appointments with a partner station pauses until both sides run this version.** What a shared appointment says now includes when its repetition ends, which both instances have to agree on. Everything else keeps working, and sharing resumes on its own once the partner has updated; nothing has to be paired again.

### Fixes

- **After answering for one child, the appointment offered a button with no name on it.** The choice of who the answer was for stayed on somebody who had just answered and was no longer on the list, so the box beside the button went blank and pressing it answered for them a second time. The choice now falls back to nobody, and the button waits until somebody is picked.
- **The chains page could fail to load the very first time it was opened.** A station being set up wrote its starting chains twice at once and the second attempt ended in an error, leaving the page empty. Chains and their assignments are now written once whatever the timing.
- **Two of the chains a station started with could not be walked to the end.** The return to the association ended with the gear still in the post, and the issue from the association was a single step that asked for gear and never confirmed it arrived, so both were reported as broken on the first day. Both are completed on upgrade, leaving any chain a station has changed itself alone.
- **A single size could not be picked from the quick selection, and the list ran away from the pointer.** Clicking a size took it and gave it straight back, so the only way to pick one was to press beside it and drag across, and the list closed as soon as the pointer left the row it hangs under. A size is now taken by pressing it, and the list stays open until it is used, cancelled, or clicked away from.
- **A question could be tied to a field of an attendance sheet the appointment does not use.** Every sheet of the station was offered at once, so two sheets each carrying a field called "Ausbilder Anfänger" were impossible to tell apart in the list. The answer was then written into a sheet nobody opens, and the field on the sheet actually in use kept asking to be prefilled. Only the fields of the sheet in use are offered now, and a tie into any other is dropped when the appointment or the template is saved.
- **A dropdown for the attendance field ran into the width beside it.** It took its width from its longest entry instead of from the box it sits in.

## v26.13.3

### Improvements

- **Members and trials no longer arrive with the right to sign in.** Signing in is something a guardian hands a child, so an import and a return from the former list leave it off. Team members, guardians and managers are unaffected.
- **Somebody entered without an address now has none.** An address was made up for them ending in `.local`, which looked like something that could be written to and could not be. The member list, the setup mail and every other place that asks whether somebody can be reached now get a straight answer.
- **Picking a member out of a long list can be searched and narrowed.** Groups, tags, the attendance sheet and the manual registration of an appointment all offer a name search and a filter by kind of member above the picker.
- **An event manager can still put somebody on the list after the deadline.** Whoever runs the event is keeping its list rather than answering it, so somebody who rang up late can still be entered.
- **An attendance made from an event starts with the people it was never open to already marked off.** They could not see the event and so could not answer it, and having them appear as undecided asked whoever fills the sheet in to rule on people who were never invited. Somebody who could see it and said nothing stays undecided, which is what the attendance itself answers.
- **An attendance sheet can be deleted again.** Whoever may take one may throw one away, and everything recorded on it goes with it.

### Fixes

- **Nobody could be put on an appointment by hand until somebody had signed up.** The whole registration section only appeared once the first entry existed, so the one person allowed to enter the first name had nowhere to enter it.
- **The sign-up button stayed after the deadline had passed.** Pressing it produced an error and nothing else.
- **An appointment offered two answers where it only takes one.** An appointment that has to be signed up for now offers signing up, and once there is a place, giving it back. One that expects everybody offers only the refusal, and once refused, taking that back. Giving either back removes the answer instead of writing down the opposite, so nobody is recorded as refusing something they were never down for.
- **Somebody who had declined was offered a place or a refusal.** They are not asking to come, so there is nothing to decide about them.
- **The description in the appointment list showed its own markdown.** Asterisks and hashes appeared as written; the opening words are now shown as the text they were meant to be.
- **The onboarding lists stayed on the dashboard after everything was settled.** A list where everything is done or thrown away asks nothing and now goes away.
- **The instance-wide storage overview would not load.** Where a station had files from before the media library existed, the page counting what every station uses ended in an error instead of showing the list. Those counts are added to the media library's own, and a count that cannot be attributed to anything is now left out of the page rather than taking it down.

## v26.13.2

### Improvements

- **An event template says who its appointments are for.** A template can now name groups, tags and individual members as well as the kinds of member it could always name, and applying it hands that audience to the appointment, where it can still be widened or narrowed. A station running one evening for the youngest group picks that group once rather than on every date of the year.

### Fixes

- **A heading in a member's profile was shown as a question nobody had answered.** The page that reads a profile listed every heading as a name with a dash beside it, so the arrangement the station made turned into noise. Headings now stand as headings there too, and short questions stand beside each other the way they do on the form.
- **A date in a profile was shown the way it is stored.** A birthday read 2019-11-03 instead of 03.11.2019, wherever a profile is read rather than filled in.
- **A date field opened its calendar on every click, so the date could not be typed.** Clicking to put the cursor on the year opened the calendar again and threw the typing back to the start. The calendar now opens once, when the field is reached, and typing carries on from there.
- **Applying an event template left the appointment without an attendance sheet.** A template naming the sheet the attendance is taken on handed nothing over, so it had to be set again by hand on every appointment made from it.
- **A new appointment asked twice for the same answer.** A field of the attendance sheet already filled in by one of the appointment's own questions was asked for again under the prefill heading, where whichever was set last quietly won. Such a field is no longer offered there.
- **The prefill section named the kind of each field in English shorthand.** It showed the raw wording the sheet stores rather than the German names the rest of the product uses for the same kinds.
- **The explanation of a question's width crowded the setting beside it.** In the event template editor the sentence under the width pushed the neighbouring selection out of line; it now sits behind an information icon next to the label.
- **A manager's own edit waited for their own confirmation.** Changing a watched profile question on somebody else's profile put the change on the list of things to be acknowledged, where the only person it was ever shown to was the one who made it. Only what a member changes about themselves waits there now; the history keeps both.

## v26.13.1

### Improvements

- **The member import translates a column into the answers that exist.** Saying what a value in the file becomes now offers the answers the question allows, the options of a choice, yes or no, or the groups the station keeps, instead of asking for them to be typed. Group columns can be translated at all now, so a file calling a group something else no longer creates a second one beside it.
- **A column is translated by the answers it actually holds.** The editor reads the whole file and lists each answer once, so a column answered the same way thirty times is one line to fill in and an answer far down the file is no longer missed.
- **Single rows of an import can be left out.** Each row of the preview can be struck out and put back, which beats editing the file when one line belongs to somebody who has left.

### Fixes

- **A member import that filled in profile questions ended in an error.** Mapping a column onto a question the station asks, a telephone number or a shoe size, stopped the whole import with a general failure and imported nobody. Those columns now arrive, with dates read as dates, numbers as numbers and yes or no as the answer it is.
- **Mapped questions never reached the imported members.** Even where the import ran through, the answers from those columns were dropped on the way in, so the people arrived with empty profiles.
- **A list carrying a parent's telephone number stopped the import.** The number was written to the parent's profile as it stood and ended the reading in a general failure, part way through, with some members already added and the rest of the list untouched. Contact columns now arrive with the rest.
- **A parent given without an e-mail address was dropped without a word.** They were neither written down nor connected to their child, though the list named them; an address is now made up for them the same way it is for a member who arrives without one.
- **A parent read out of a single column carried their surname twice.** A column headed with the contact's whole name left them recorded as "Rita Sommer Sommer", the child's surname standing in for the one that seemed to be missing. The last word of a whole name is now read as the surname it already is.
- **Reading the same member list a second time made a second copy of everybody.** A row is matched on its address, and where it carries none, on the name within the station, so importing an updated list adds the new people and passes over the ones already there. The result says how many were passed over and who they were.

## v26.13.0

### New Features

- **Ember walks you through your first steps.** Where the introduction tour ended, a short list of things to actually do now begins: fill in the profile, choose where notifications go, answer the next event, subscribe the calendar. Ember points at the button to press and the page stays usable throughout, so the way is learned rather than watched.
- **Setting up a station and the instance comes with the same guidance.** Managers get the steps their station still needs beyond the setup wizard, administrators the ones the instance needs, each on their own start page. Both lists are shared: what one manager settles is settled for the next, and it says who settled it.
- **The station has a media library.** Everything the station has uploaded lives in one place at `/station/media`, with folders, tags and a search, and every editor reaches into it. Anyone who may log in can upload and insert what they uploaded themselves, so a picture belongs in a board ticket as readily as on a public page.
- **News entries can hand a file over.** An entry carries attachments picked from the library, named and ordered as the author likes, and they appear as downloads under the text rather than inside it. They travel with the blog feed and to partner stations, so a reader elsewhere is handed the same file.
- **A news entry can be written with the page editor.** An entry can be switched from the plain text field to rows and columns, with images beside the text, callouts, galleries and code blocks. The switch is one way: the text already written moves into a single block and nothing is lost, but an author who wants the plain field back writes a new entry.
- **The instance can say something to every station at once.** Under Stations → System news an administrator writes a notice that appears in every station's own news list, from Ember rather than from anyone in the station, with a System badge beside it. It can be limited to certain member types, it notifies only when asked to, and correcting or withdrawing it does so everywhere at once.
- **The instance keeps a library of its own.** Pictures and files used in a system notice belong to the instance rather than to one station, so a station clearing out its unused files cannot leave a notice with a broken picture. They are uploaded and picked while writing the notice, and served to every station that reads it.
- **A wiki article can be written the same way.** A markdown article switches to the page editor as a news entry does, which is what a training document with a diagram beside its explanation needs. Search, the PDF export and the version history keep working; old versions can be read but not restored, because what is stored is derived from the blocks.
- **A station decides how gear moves, in every direction it moves.** Under Inventory → Chains there is a chain for each way gear travels: issued by the body above into the store or straight to a member, handed back from the store or from a member, exchanged, and asked for. Each one is edited step by step, with steps renamed, reordered and removed: what a step is called, who confirms it, which of the two pieces it is about and where that piece is afterwards. Which chain applies follows the owner of the gear and who is at the other end, so one inventory holding both can reach different chains for different rows.
- **Every chain begins with a request and ends with the person holding the gear confirming they have it.** A member sees what is on its way to them under Inventory → My equipment and confirms the receipt there, so what a station has handed over is recorded by the person who took it rather than claimed on their behalf. Where somebody never answers, a manager can still force the step with a note.
- **Everything a member holds can be asked for at once.** One button on their equipment page starts a return for every piece they have, each on the chain that fits it: the station's own gear back to its store and the association's into the post.
- **Stations can belong to an association.** An administrator creates one under Admin → Associations, and whoever runs it gets their own area at `/cluster`, with rights counted separately from those held at any station.
- **A station asks to join an association, and the association answers.** Only a station's owner can apply, under Manage → Association, and the association approves or refuses it with a reason both sides can read. An association can also create stations of its own, which belong to it from the first moment.
- **Stations in an association are connected without anybody arranging it.** Joining one connects the station to the association and, unless the association turns that off, to every other station under it, with calendars, knowledge, gear and the rest already shared both ways. Those connections are the association's, so neither station can end one, and the one carrying the association's own content cannot be paused either.
- **An association decides what its stations may use, how they look, how much room they have and where it is kept.** A module it switches off is locked at every station, with the association named as the reason and nothing already put in it deleted. Colours, theme, shape and logo are handed down as a starting point or locked outright, one by one, and storage is shared out of a pool the instance grants. An association can also keep its files on storage of its own, for itself alone or for every station under it, and either let its stations bring their own or hold them to what it decided. Nothing moves on its own: a station whose files are not yet where the decision says they belong is listed as such and carried across one at a time, and a station joining or leaving takes its files with it before the membership changes.
- **An association has its own members, and one of them can look after every station at once.** Who acts for the association is set there, by role, by grants of their own or through a group, all three separate from anything they hold at a station, and all three edited with the same permission picker a station edits its own members with. Nothing at a station makes somebody a member of the association above it, however senior they are there; belonging is always granted at the association, and it opens its pages and nothing it governs. Somebody trusted with it can also search and edit the people at every station under the association, except their own membership and any station's owner.
- **An association can ask its own questions in every member's profile.** The fields it adds appear in the same form as the station's own, marked as the association's, and are read-only at the station unless the association says otherwise. Changes land in the one change history a profile already had, and the answers are cleared when a station leaves while the history stays.
- **An association keeps its own gear and answers for it.** It sees every piece it owns and where each one is, and the steps of an exchange or a return that only it can confirm wait in a list of its own. An association that does not keep its gear here says so, and then its stations work exactly as they did before.
- **An association can tell its stations something.** News it writes, appointments it makes and articles it files reach every member station, all with the association as the sender, and it writes them on the same screens a station writes its own with: folders, tags, versions and restrictions in the wiki, categories and registrations in the calendar, the page editor in both. Nothing is copied: the stations read what was written once, over the connection they already have.
- **Signing in with a username instead of an email address.** Under Account → Profile anyone can pick a name to sign in with, and the address keeps working alongside it. A guardian can give one to a member or trial member in their care under Profile → Managed profiles, which is what lets a child with no address of their own sign in at all: everything Ember would write to that member, the invitation to set a password included, goes to their guardians.
- **The directory groups stations by their association.** Stations that answer to the same association appear under its name instead of scattered through the list, and everything else keeps its own place below. An association has no page of its own; only its stations do.
- **Ember can be installed like an app.** Where the browser supports it, Ember goes onto the home screen or into the dock and opens in a window of its own, offered with a single button among your first steps. Browsers that make no such offer keep the written instructions for a bookmark.

### Improvements

- **Date and time fields open their picker by themselves.** Reaching such a field opens the calendar or the clock the browser provides, instead of leaving the small icon at the field's edge to be found first.
- **A guardian sets the password of a child without an address of their own.** Under Profile → Managed profiles the password now stands beside the username, so there is no waiting for an invitation that lands in the guardian's own postbox either way. A member who does have an address of their own keeps setting it themselves.
- **The wiki of an association can go on the public web.** A switch above the wiki puts it there, with the same three states a station has, and the address it answers at stands beside the switch. Until now an association had no way to publish anything at all: the setting existed but nothing could reach it.
- **An association can say which of its stations a wiki entry is for.** Everything it writes still goes to all of them unless it says otherwise, and naming stations on a folder applies to everything inside; an entry within can narrow that further but not reach past it.
- **Folders of an association's wiki arrive at its stations as folders.** What the association sorts into folders was flattened into a loose list of articles on the way; the structure now survives the trip and opens where the reader expects it.
- **Who may see a wiki entry sits in its own place.** Visibility is its own point in the menu of every folder and article, beside Edit, rather than a section at the foot of the edit dialog. Editing keeps the name, the description and the tags.
- **A wiki tile says how far its entry reaches.** A green eye marks an entry on the public web, a blue one an entry every connected station reads, and a yellow one an entry shared with only some of them or only some kinds of reader. No eye means it stays here. Hovering over an eye says what it means.
- **A station can share a wiki entry with only some of the stations it is connected to.** Sharing was all or nothing before, and only reachable by not sharing at all. Not passing an entry on remains the default and the normal case.
- **A folder shared by somebody else can be left again.** Opening one showed its contents with no trail back, so the way out was the browser's back button. The path now names the folders that were shared, up to the wiki itself.
- **The visibility picker says what the standard actually is.** Where it only offered "standard" before, it now names which one that is for this wiki: public unless an entry says otherwise, or not public unless an entry says so.
- **A role named on a shared wiki entry is the reader's own role.** An entry marked for the leadership reaches the leaderships of the stations it was shared with, rather than meaning nothing once it crosses to another station.
- **The public setting of a wiki no longer disappears when the wiki is not public.** It stays visible and says that the public wiki is off and where it is switched on, instead of vanishing and leaving nobody able to find it.
- **A date of birth can be asked of each kind of member separately.** Asking the team and asking the guardians are two questions no single person answers twice, so both are allowed. A date of birth asked of a group still blocks every other, because a member belongs to any number of groups as well as to a kind.
- **Reordering profile questions is one save instead of one per question.** Dragging a question in a list of twenty sent twenty requests and was slow enough to notice. The whole order is written at once.
- **A reminder before registration for an event closes.** Three days and one day beforehand, anyone who has neither accepted nor declined is told, along with whoever answers for them. The notice names whose answer is missing, so a guardian can tell their children apart.
- **The dashboard says what is still waiting for an answer.** Events whose registration is closing and which nobody in the household has answered get a section of their own, with the soonest first, and can be declined straight from it.
- **A household answers an event in one go.** Somebody who answers for more than one person, their own membership and their children, ticks who the answer is for instead of walking the same screen once per person. Where the event asks questions, each person gets their own tile, because the answers belong to the person and not to the household.
- **An answer can be changed until registration closes.** Accepting and then finding you cannot come is now something you can say. After the deadline only whoever runs the event can change it, and coming back after declining means signing up again rather than getting the old place back.
- **A question under a system notice reaches the instance.** Anyone may comment on a notice from the instance. A station sees the comments written in its own station, and the administrator sees all of them with the station each came from, so a question asked under a notice can be answered.
- **Every text editor can insert a picture.** Where an editor only accepted a pasted address before, it now opens the media library to browse, search, upload and insert. News, board tickets, event descriptions, the wiki and the page editor all gain it at once.
- **Clearing out unused files leaves what members brought in.** A file nothing points at is still offered for removal, but one somebody uploaded themselves is kept: a picture can outlive the first place it was used.
- **Gear kept for the body above a station finds its owner when the station joins one.** Equipment already recorded as belonging to the municipality or the association keeps its place, its size and whoever has it, and the association it now names sees it in the list of what it owns. Nothing is moved or recreated, and an exchange already under way carries on.
- **The demo instance has an association over it.** The demo station now answers to one, alongside a station the association made itself, and it comes with people holding each of the association's roles, gear resting in every state a piece can be in, two questions in its members' profiles, and news, an article and an appointment of its own. A neighbouring station's request to join is still waiting, so the screen that answers them has something on it.
- **An exchange opens as the chain it is walking.** The history button now leads to the whole run rather than a list of status changes: every step with the party it belongs to, the ones behind it stamped with who acknowledged them and how, and on the current one either the single button you may press or the sentence naming who is being waited on.
- **Members report their own gear missing.** Under Profile → My inventory anyone can say they cannot find something assigned to them, and a guardian can say it for the person they look after. A station can ask for a short note with the report, under Inventory → Configuration; the note is shown beside the item afterwards.
- **A station asks the association to replace something that is gone.** Losing track of a piece is the station's own business and reaches nobody; asking for a replacement is a separate step on the item's page, carrying the manager's own note beside what the member wrote. The association answers it in its movements queue by sending a replacement or refusing with a reason, and the piece stays recorded as missing either way.
- **An association takes people on at its stations.** The list of members across the stations now offers it, and the first question is which station they join, because a member belongs to one. Somebody who is not meant to sign in is recorded the same way a station records them.
- **An association orders gear into its own store.** Its Inventory → Procurement tab records what has been ordered without asking which person it is for, because an association buys for its store and hands out afterwards. Marking an order arrived puts the piece in the association's store, ready to be sent to a station.
- **What an association requires of its people is counted at the station.** A requirement the association writes now stands on the station's own requirements page, named after the association and not editable there, and gear the association owns counts towards it. It can be written for a group of stations rather than for all of them, so what a water rescue station has to hold does not become a rule at every other one.
- **The association's figures are grouped by what the gear is.** Its Inventory → Statistics tab lists jackets, helmets and boots as blocks of their own, each with the sizes underneath it and how many are still in its store, instead of one total over everything. Only what the association owns is counted; what a station bought itself stays the station's business.
- **An association reads and adds to a member's documents.** The page it opens on somebody at one of its stations now shows what is filed about them under the questions, and offers to put a document there. Labelling, binding it to further members and removing it stay with the station, because the document belongs to the station that holds the person and stays there if that station leaves.
- **A station asks the association for something.** Under Inventory → Overview it names what it needs and in which size, and the association sends a piece or refuses with a reason; both ends follow it in their movements. An association opening its Inventory → Configuration for the first time finds the usual chains already written, one per purpose, rather than an empty screen.
- **An association sends gear out to its stations.** Under Inventory → Stock it opens a screen that asks for a station, then for the pieces, and sends the lot as one consignment: the station confirms one arrival rather than one per piece, and everything in it counts as on its way until then. Only what is resting in the association's own store is offered.
- **An association says what a loss report has to carry.** Under its Inventory → Settings it asks for nothing, for a note, or for a document as well, and a report short of that is refused before it is raised. What arrives is read in one place: both notes with the names behind them, and the file beside them.
- **A movement tells whoever's turn it is, not always the station.** When a step is acknowledged, the message goes to the party the next step belongs to and to nobody else, so its arrival is itself the signal that something is waiting. A refused movement tells both ends, with the reason where the member asked.
- **A member hears about the access their guardian hands out.** Switching signing in on or off now tells the member by mail, naming the station it was decided at, and an account nobody has set up yet is sent the invitation to set a password instead. The mail waits a few minutes, so a switch flicked by mistake and flicked straight back reaches nobody at all; `auth.managedLoginNoticeMinutes` sets how long it waits.
- **Ember runs on 64-bit ARM machines.** It is now built for ARM as well as for x86, so a Raspberry Pi 4 or newer serves an instance with nothing extra to set up. The machine has to be running a 64-bit system, which on a Raspberry Pi means the 64-bit Raspberry Pi OS rather than the 32-bit one.
- **An exported question catalog says where its questions came from.** The file carries the language they are written in, where they came from, who wrote them and the terms they may be used under, and the station importing it keeps all four beside the catalog.
- **A question catalog file brings only the categories it uses.** Importing one no longer drags the exporting station's entire list of categories across, and a category the receiving station already has under that name is used rather than a second one created beside it.
- **A sheet of questions can build a whole new catalog.** The import on the catalog list now takes a table as well as a catalog file, asks what the catalog should be called, and creates it. Adding questions to a catalog that already exists takes both kinds of file too, so neither format is tied to one place any more.
- **Every import shows what would arrive before anything is created.** Questions from a catalog file now go through the same preview a table did: each one can be corrected or left out, and nothing is written until it is confirmed.
- **A table can carry more about each question.** Alongside question, answer, category, type and points, the import now reads a hint, an image address, wrong answers, the points per answer, and how many answers an enumeration asks for and in which order.
- **Wrong answers a table has no column for can be filled in as a list to pick from.** Naming the wrong answers in their own column turns a fill-in-the-blank into a choice rather than an empty box, and marks them apart from the right ones in a multiple-choice question.
- **Invented wrong answers are shown before they are kept.** Where the import is asked to think up wrong answers for a multiple-choice question, they now appear in the preview and can be corrected or dropped, instead of landing in the catalog unseen.
- **The import says what the file has to look like.** A panel in the import lists every column a table may carry and every field of a catalog file, each with what it means and whether it is required, plus what each question type expects. The same reference stands in the help centre.
- **An example file to start from.** The import hands out a table and a catalog file carrying one question of every type, both ready to import unchanged, so a file can be built by editing an example rather than by reading a description of one.
- **A question can be reported while training.** Whoever is training says in their own words what is wrong: an answer that is out of date, a question that reads two ways, two answers that both fit. The note lands on the question itself.
- **Reported questions carry their notes in the catalog.** Each note stands at the question it is about, with who wrote it and when. Working it in and marking it done removes it, so what is left on a catalog is only what is still open.
- **An event template can be copied.** Duplicating one takes its settings, its questions, its reminders and who it is for, and opens the copy straight away, so the second variation of an evening starts from the first rather than from an empty screen.
- **The questions of an event template can be reordered.** Arrows on each question move it up or down, instead of deleting everything below the misplaced one and typing it in again.
- **A list of gear shows what is actually there.** A piece handed in for an exchange leaves the member's equipment the moment they hand it over, and one on its way to the association leaves the station's stock and its figures. Both appear instead under the running exchanges, by name, with the step they wait on.
- **A member takes their own exchange back.** Asking for a bigger jacket and finding the next morning that it fits after all no longer needs the station: the request can be withdrawn from Profile → My equipment for as long as the piece is still with the member. Once it has been handed in, calling it off is the station's to do.
- **Calling off an exchange no longer pretends the gear came back.** A piece already in the post stays where it got to rather than reappearing on the member, and everyone involved is told what happened and where it stayed.
- **A required piece counts as present while it is being exchanged.** The equipment check asks whether somebody is equipped, so a jacket in the post no longer reads as a gap for the weeks an exchange takes, and the line says how many of them are away in an exchange.
- **Every list that can be reordered is reordered the same way.** Each row carries an up and a down arrow, and on a device with a mouse a grip beside them to drag it with. Lists that could only be dragged can now be sorted on a phone, and lists that only had arrows can be dragged.
- **A question can take half or a third of a row.** Event templates and attendance sheets now offer the widths profile questions already had, with a drawing beside the list showing how the form will be laid out. A sheet of short questions no longer runs to one line each.

### Changes

- **Files move out from under Pages.** What was Pages → Files is now Media in the sidebar, at `/station/media`. It is the same library with the same contents; it simply belongs to the station rather than to its website.
- **Station media moves to a new place on disk.** On the first start after the upgrade each station's media is moved into its new folder, one station at a time, and that station is read-only while its own move runs. An interrupted move picks up where it stopped on the next start, so nothing has to be repeated by hand.
- **A station cannot rename, delete or lend on gear it does not own.** Handing it to a member, shelving it, checking it and reporting it missing all still work, because those say where the gear is. What it is, and who else may borrow it, stays with the owner.
- **A station in an association cannot be moved to another instance.** Transferring it would leave the association holding a station that is no longer there. Leave the association first, and the transfer works as before.
- **An item says who owns it.** Every piece of gear is recorded as belonging either to the station itself or to the body above it, the municipality or the district association, in place of the internal and external labels it carried before. Members are no longer offered as owners, because gear a member bought was never tracked here.
- **An item also says who has it.** Alongside its owner, a piece of gear now records where it actually is: in its owner's store, at the station, with a member, lent to a partner or missing. An item's page shows both, and the lists of what a station holds follow what it has rather than what it owns.
- **An exchange is a chain of steps a station works through.** Gear moving between a station and the body above it walks a named chain instead of five fixed statuses: announced, taken back, posted, replacement received, replacement handed over. Every step is one somebody at the station actually saw, and the chain can be renamed or reshaped under Inventory without losing the wording a finished exchange was walked under.

### Security

- **A news entry could be read from another station.** The lists never offered it, but asking for an entry by its address answered in full, to anyone logged in anywhere, and the comments under it with it. An entry is now readable only by the station it belongs to, and only by the people it is addressed to.
- **A mention could reach into another station.** Naming a group, an event or a single member in a comment addressed them by a number that counts across the whole instance, so a comment written in one station could notify people in another and hand them what it said. A mention now only reaches the station the comment was written in, and the older way of writing one, which carried no station at all, no longer notifies anyone.
- **Waiting-list sign-ups could be used to send mail to strangers.** Both public sign-up routes, the invite link and the open list, accepted as many registrations as anyone cared to send and mailed the addresses written into each one, so they could be pointed at somebody who never asked for it and could use up the instance's daily mail allowance, taking password reset mails with it. Sign-ups are now limited per sender and per link, and answer `429 Too Many Requests` beyond that.
- **A question-generation job could be collected by another station.** Asking for the result of a running generation by its address answered anyone on the instance, and collecting it cleared the result, so the station that started it never saw its own questions. A job now answers only to the station that started it.
- **Asking for another station's record no longer confirms it exists.** The answer used to tell "not allowed" apart from "not there", which told anyone trying addresses that a record exists somewhere on the instance. Both now answer the same way: not found.
- **Pages declare what they are allowed to load.** Every page now carries a content security policy: a script runs only when it comes from Ember itself and carries the one-time marker minted for that page, which an injected script cannot have. The policy is sent for observation and refuses nothing until an operator sets `NUXT_CSP_MODE` to `enforce`, so an upgrade cannot break an embedded map or video.
- **Lending conversations were readable by the wrong partner.** The messages exchanged about borrowing equipment could be read by any partner station that asked for them by their address, not only by the two stations doing the borrowing. A partner is now answered only for the requests it is part of.
- **A partner station could rewrite board comments anywhere on the instance.** Editing or deleting a comment on a shared board checked the board but never the comment, so a partner allowed to write on one board could change or remove any board comment the instance held, including those of stations it had never been paired with. A comment now has to belong to the ticket it is addressed on.
- **A partner station could read what was never shared with it.** Asking for a wiki article, a quiz catalogue or a test protocol by its address answered for anything the paired station held, shared or not, and a catalogue is answered together with the correct answers to its questions. A partner is now served only what the station actually shares with it.
- **A board attachment was not tied to the ticket it was asked for.** Downloading or deleting a ticket attachment checked the board in the address but never the attachment itself, so a deletion could remove the record of an attachment belonging to another station. An attachment now has to belong to the ticket named in the address.
- **A request could pull in a record from another station.** Adding someone to an attendance list, linking a ticket or a wiki article to a board ticket, and swapping a question into a test each accepted a second record named in the request without asking where it belonged, so a name, a title or a question from another station could be drawn into the caller's own screen. All four now accept records of the caller's station only.
- **Reviewing profile changes reached other stations.** Someone charged with reviewing changes to member data could read and acknowledge the changes of a member in another station, which cleared them from the review that station relies on to notice edits to its own records. Reviewing is now limited to the members of the reviewer's station.
- **Event template reminders were open to other stations.** The days before an event on which a template sends its reminders could be read, and silently changed, for any template on the instance, so someone elsewhere could decide when another station's members hear about their own events. Reminders now belong to the station the template does.
- **Found items, lending blocks and board bookmarks could be removed by strangers.** A lost-and-found entry could be read and deleted from any station, a lending block holding equipment back from a partner could be lifted by another station, which quietly reopened that equipment for borrowing, and a bookmarked partner board could be removed from someone else's list. Each of these now belongs to the station or the member it was made in.
- **Member lists were readable from another station.** Whoever held the right to manage groups or tags in their own station could ask for the members of any group or tag on the instance and receive another station's member records, the rights that group grants, and the groups and tags a named member carries. All of these now answer only within the station of the person asking.
- **Event discussions were open to every station.** Anyone logged in anywhere on the instance could read the comments under any event, including the names of the members who wrote them, write into that discussion, and, holding the event right in their own station, delete comments belonging to another station. Comments are now readable and writable only within the station the event belongs to.
- **Test protocols could be read and changed from another station.** Anyone holding a test protocol right in their own station could open, rewrite or delete another station's protocols, along with their test runs and the results of everyone in them, by addressing them directly. A protocol, section, item or run is now answered only for the station it belongs to, and a run is filled only with members of that station.
- **A failed storage test said too much about the network.** Testing a station's storage connection answered with whatever the machine reported, which told a refused connection apart from a silent one and made the button a way to look around the network the server sits in. The test now reports a plain failure, and the detail goes to the server log where an operator can still read it.
- **Answers from the server carry browser protections.** Every response now tells the browser not to guess what kind of content it holds, refuses to be displayed inside a frame on another site, and keeps the full address of the page from travelling along as a referrer; over HTTPS it also asks the browser to stay on HTTPS. Guessing the kind of content was how a file meant to be downloaded could still be treated as a web page and run.
- **A saved link could make the server fetch anything.** Saving a wiki link without a name or description had the server open that address to read what the page calls itself, including addresses reachable only from inside the network Ember runs in, and stored what it found where the member could read it. The lookup now goes to public addresses only, at every step of a redirect.
- **Formatted text could carry a script.** Text written with formatting, such as an event or ticket description, a wiki article, a page block or a profile field, was shown to readers exactly as it was written, so instructions hidden inside it ran in the browser of everyone who opened the page, visitors to a station's public site included. Formatted text is now cleaned before it is shown and keeps nothing but its formatting.

### Fixes

- **Importing a question catalog from a file never worked.** Any file that actually held questions was turned away with a general error, so a catalog exported at one station could not be brought into another at all. Importing works, and a file that really is faulty now names every place something is wrong with it and creates nothing until they are sorted out.
- **The fairness ranking stayed empty for an event in no category.** Deciding who gets a place shows how often each member was registered, accepted and turned away, and for an event that belongs to no category that list could not be fetched at all. It now covers everything the station has done, which is the only sensible comparison when the event names no category to compare within.
- **Partnerships did not follow a station that moved.** When a station was transferred to another instance, the partnerships other stations kept with it were meant to point at its new home, and the step that does that failed outright. They now follow the station, so a partnership keeps working without anyone touching it.
- **A demo instance showed no station logo and an empty file library.** The rule that stops uploads on a demo was also refusing to hand back what was already stored there. Reading works again, while uploading stays disabled.
- **A question on an event template asking for a member of a group could not name the group.** The choice was missing from the template, so the question was saved without one and answered with nobody. The groups are offered there as they are everywhere else.
- **The kind of an attendance question was shown untranslated.** The list of questions on a sheet printed the raw wording behind each kind instead of its name. Each one now reads as it does in the form that sets it.
- **The login button appeared for people who were already signed in.** On a page rendered by the server there is no way to tell whether the browser is carrying a session, and it offered the login anyway until the session came back. It now shows neither until it knows, and the account menu takes its place as before.
- **Signing out and back in on the same browser kept the previous person's stations.** The list of stations and associations an account may act for outlived the session that fetched them, so the next person to sign in was offered the ones before them until the page was loaded afresh. Signing out clears them.
- **A shared article could be listed twice.** An article reachable both on its own and through a shared folder appeared once for each way in. It is listed once, however many shares reach it.
- **Gear a partner had borrowed still looked free.** Equipment lent out to a federation partner could be handed to a member or offered in another lending request while it was away, because only the assignment was checked. It is now held back until the partner has given it back.
- **Exchanged gear the station does not own.** In an inventory holding gear of both owners, completing an exchange put the returned item into the station's free stock even when the station had never owned it. The exchange now follows the owner recorded on the item.
- **The installer set up an instance the machine could not run.** On a machine Ember is not built for it wrote everything out and started containers that stopped again at once, over and over, with only a format error to go on. It now checks the machine before it writes anything and says plainly what is wrong.
- **A second-factor confirmation could stop counting shortly after it was given.** A session renews itself in the background while you work, and the renewal used to forget both the confirmation just made and any device you had asked it to remember; it now carries them over.
- **A refused security confirmation left the action with nothing to answer.** Where the confirmation was accepted but the action turned down again, no new prompt appeared and only a general error showed; it is now offered once more, and a message says plainly when the instance keeps refusing.
- **Staying signed in made the session shorter, not longer.** Ticking the box on your own machine gave half an hour where leaving it unticked gave a full hour; a device you vouch for now keeps its session for thirty days, and an instance that set `auth.sessionMinutes` itself keeps the value it chose.
- **Being signed out when a station could not be found.** In some cases the station a browser had selected was no longer there, and rather than saying so, every request looked as though the sign-in had ended and put the reader back on the login screen. Whether a station can be found no longer decides whether somebody is signed in.
- **The sidebar did not always mark where you were.** On a number of pages the section holding the page you had open stayed unmarked, and elsewhere a section was marked on every page whatever you were looking at. The section you are in is now the one that is marked, and it is the only one.
- **Forcing the rainbow flag had no effect outside the application.** Switching it on showed it on the pages you see after signing in, and nowhere else: the landing page, the login page and the public station pages kept the plain wordmark whatever the setting said. It now appears everywhere.
- **The forced pride flag did not look like the one June brings.** Switching it on under Settings → General coloured the letters of the logo with the flag rather than showing the flag behind them, so it read as a different thing from the one that appears on its own in June and July. It now looks the same however it was switched on.
- **The sitemap pointed search engines at an address they could not reach.** Every address it listed was built from the host the request arrived on, which for a sitemap fetched through the web server is one that exists only inside the deployment, and the answer was then kept for six hours. It now uses the instance's configured public address, so a search engine can follow what it finds there.
- **The help centre search found nothing.** Typing an ordinary word into it returned no results at all, on any page but one, so the only way through the help centre was clicking down the tree. It searches the whole help centre again, the association's own pages among them.

## v26.12.0

### New Features

- **Members have a document store.** Every profile carries a tab for the files that concern that member, and Members → Documents holds the whole store, a page at a time. A document can belong to several members at once, or to none of them, and it is bound to further members while it is open. Images, text files and PDFs are shown in the application rather than only offered for download, and the tile shows a picture of the document, for a PDF its first page.
- **Documents can be searched by what they say.** The search reads the title and, where a file can be read at all, the text inside it, so a PDF is found by a word in it. Free-text labels sort the store further and are written as they are needed rather than set up in advance.
- **A data export carries the documents too.** What somebody receives when they ask for their data now lists the documents held about them and holds the files themselves, the withheld ones included.
- **A document can be kept beyond a membership.** What is marked to be kept survives its members being marked former, which is what a legally binding document needs; everything else goes with them. A document can also be kept from the members it belongs to, so it is seen only by those who may read other members.
- **Profile fields can be arranged rather than only listed.** Each field takes a whole row, a half or a third, so the short ones stand beside each other, and a new field type is a plain heading that asks for nothing and appears in no export. Under Members → Configuration a preview shows the arrangement as it will be filled in.

### Fixes

- **Rights stay whole.** In some cases it could happen that a member held only part of what their role allows, so pages they are entitled to refused to open until the instance was restarted. A role now hands out all of its rights or none, whenever it is asked.
- **A field template on the group tab lands in the chosen group.** Fields added from a template belonged to no group at all and had to be assigned by hand afterwards. A template now takes the group that is being configured.

## v26.11.12

### New Features

- **Ember installs itself in one command.** `curl -fsSL https://ember-panel.de/install.sh | bash` asks the handful of things that differ between installations, writes the compose file, starts everything and shows the login it created. It offers a port on the machine, which is what a VPN or a local instance wants, or an existing Traefik; PostgreSQL is brought along or joined where it already runs; and the directories for the configuration, the files and the database are chosen rather than assumed.
- **An installation can be clicked together beforehand.** Under `/install` the same questions are answered in the browser, which gives back a six-character code. The command carries only that code, so what has to reach the server is short enough to read out. The code lasts two hours, and the database password is never part of it.
- **A waiting list can work with ages.** A date field set to the type date of birth gives the list an age to go by: it can refuse a registration below a minimum age, and it marks everyone still under the age for joining so they are told apart from those merely waiting their turn. Those entries can be hidden while the list is worked through. An existing date field becomes the date of birth without losing the answers already given.

### Improvements

- **Mail left behind by a stopped delivery can be sent again.** The overview no longer only counts them: it lists each one and offers to put it back in the queue, singly or all at once. Mail that is being sent right now stays untouched.
- **The waiting list shows the date of birth in its own column and sorts by any of them.** Every column heading sorts, the list still opens on the highest score, and a column picked afterwards starts at the top of its own order.

### Fixes

- **A profile field made for a group stays with that group.** It appears under its group and can be filled in there. Fields that ended up without a group are offered for assignment at the top of the group tab under Members → Configuration.
- **Answers in the waiting list read the way they were given.** A date appears as a date and a yes as a yes, in every column a list has been set to show.

## v26.11.11

### Improvements

- **The log is narrowed by the class and the thread it came from.** Both are offered as lists with a count each, searchable so one that is too quiet to sit near the top can still be picked, and threads of the same pool count as one rather than as forty. A line's severity now carries its colour, and a line holding a stack trace says so before it is opened.

### Fixes

- **The link for changing your address opens a page.** Confirming a new email address leads somewhere that says what happened, and it says which of the two confirmations is still outstanding rather than reporting the change as done after the first one.
- **A selection field shows the choices it was given.** The options of a waiting list field appear in the list, come back when it is edited, and fill the dropdown on the public form and on an entry.
- **The scoring formula suggests the fields again.** Opening a bracket lists every field of the waiting list, the waiting-time values and the age function, instead of waiting for a letter that has to be guessed first.
- **The legal pages open when the address is entered directly.** `/privacy`, `/terms` and `/imprint` load whether they are reached through a link or opened fresh, and they say so plainly if the text cannot be fetched instead of failing outright. The shipped deployment files now set `NUXT_BACKEND_URL`, which an installation with its own files must set too.

## v26.11.10

### New Features

- **The instance log can be read from the application.** Under Monitoring the log of the running instance is searched by message or by logger and narrowed to the severities you want, without reaching the server. It is kept in the database only when an operator switches that on under Settings, where the severity and how many days to keep are chosen; the console and the log file always hold everything regardless.
- **A mail overview says where the post stands.** Under Monitoring there is now a page for what became of the email: how much waits, how much a provider accepted, what it reported back afterwards, and which provider each waiting message is standing at. Every provider shows what it has sent today against its allowance.
- **A provider a domain refuses is not asked again.** When a receiving domain turns away the sending server rather than the message, that pairing is remembered and the provider is skipped for that domain instead of spending an allowance on a refusal that is certain. The block lapses on its own after a week, and the mail overview names every one that stands and lets you lift it by hand once the matter is settled.
- **Stay signed in on your own device.** The login screen offers to keep you signed in, and only then does the session run for the long duration. Without it a session ends after an hour, which is what a shared or borrowed machine should get. It says nothing about the second factor: that stays a separate choice.

### Improvements

- **A stuck message says so instead of looking busy.** The mail overview marks a waiting message that no provider can currently carry, so a queue that will never move is told apart from one that is merely working through.
- **The log file no longer grows without end.** It rolls at 100 MB, keeps two weeks or 2 GB of history, and compresses what it rolls, instead of writing a single file per start that nothing ever removed.
- **Sessions may last up to thirty days.** An operator sets how long a session runs on a device somebody vouched for, and separately how long it runs otherwise, under Settings → Security. Signing in over and over frustrates more than it protects, and signing out or changing a password still ends every session at once.
- **The consent text has room to be read.** The window asking to agree to data processing is wider on the login screen and shows more of the document at a time, rather than presenting it in a column the width of a password field.
- **The platform statistics count more.** Mail on its way out, delivery blocks that stand, accounts secured with a second factor, upcoming appointments and their registrations all have a figure now, and two new charts show registrations across the last thirty days and how attendance was answered overall.

### Fixes

- **Chart headings and legends stay clear of the chart.** A heading, a legend and the label on the value axis each keep their own place wherever a chart shows them together.
- **Panels keep an even distance on the statistics page.** Every block on the page is separated the same way, including the first one under each heading.

## v26.11.9

### New Features

- **Mail providers are one list, worked from the top.** An instance and a station each keep an ordered list of providers instead of one provider plus a set of stand-ins behind it. Every entry is edited, moved, tested and given its own delivery address the same way, and the first is simply the first.

### Improvements

- **Every provider carries its own daily allowance.** Free tiers are sold by the day, so an entry that has sent its share hands the post to the next one instead of holding it until tomorrow. A station's overall daily and monthly caps give way to this: the allowance now belongs to the provider that actually has one.
- **A test mail goes to any address you name.** Any provider in the list can be sent a test mail, not only the one currently carrying the post, and to any address rather than only your own. A provider further down is no longer found to be misconfigured at the moment everything above it has run out.
- **Every provider has its own address for delivery reports.** The address ends in the report format the provider sends, so a list holding two different providers is offered two different addresses, for a station as much as for the instance.
- **A section for each email provider is ready to switch on.** The privacy policy ships one written out for Brevo, Sweego, Twilio SendGrid and rapidmail, naming the company behind it, its address and where it processes, plus a blank one for any other server. All ship switched off, and only the one naming the provider in use belongs in the document.
- **A section for Cloudflare is ready to switch on.** An instance reached through Cloudflare passes every visitor request through their servers, so the privacy policy ships a section saying what is processed there, on what legal basis, and that the contracting company sits in the United Kingdom while processing also happens in the United States.
- **You choose which shipped sections to load.** Under Settings → Legal each row leads with the heading it carries, says whether it would replace a section already in the editor, and offers its full text to read beforehand. Selecting everything takes the document as Ember lays it out and leaves the alternatives, such as the several email provider sections, to be picked by hand.

### Fixes

- **Icons arrive with the page itself.** The public pages, the login page and the help center carry their icons in the page the server sends, so they are there from the first moment and stay there when scripts are switched off.
- **Queued mail is no longer stranded at the daily limit.** Reaching the limit leaves the remaining messages waiting for the next attempt instead of leaving them behind.
- **A malformed request says what is wrong with it.** A request the server cannot read is answered with the reason and the field it stumbled on, rather than a bare failure.

## v26.11.8

### New Features

- **Read and write permissions for the wiki.** A folder or file can now say what its audience may do with it, not only who sees it: read only, read and edit, or full access including deleting and publishing. A group can be given reading rights on a directory without being able to change anything in it.
- **Ask questions when someone registers for an event.** An event can ask everyone signing up for extra details - shirt size, number of guests, what they are bringing - as text, number, yes/no, date, choice or member. Each question can be mandatory and can start from a default value.
- **Answers stand next to the registration.** The answers marked for the list appear beside the member's name in the registration list, and number questions get their total above it. Event templates carry their questions into every event created from them.

- **Placeholders for details that repeat across the legal documents.** A name in double curly braces stands in for a value - the operator's name, address or email address - and is filled in once under Settings → Legal. Ember finds every placeholder written into any document by itself and applies the same value across all document types and languages.
- **The privacy notice lists what stays in your browser.** Privacy policy and consent text carry a section naming every value the application keeps in your browser, what it is for and how long it stays - grouped into what login needs, what a single feature needs and what only remembers a display preference. The section writes itself from the application, so it stays correct as the software changes.

### Improvements

- **The attendance buttons say what they do.** Marking someone present, absent or excused now carries a name, so a screen reader announces it and hovering shows it.

- **Steps are written straight into the procedure.** Adding a step puts an empty row in the list instead of asking for its title in a dialog first. Every field of a step was already editable in that list.
- **A profile field can be marked as the date of birth.** The new field type behaves like a date field and can serve as the source of a calculated age. A station has one of them: once a field carries it, the type is offered again only after that field is deleted or changed to something else.
- **Terms of service now cover what the product actually does.** The shipped terms describe public pages, sharing with partner stations, AI-assisted question generation, feeds and exports, the obligations of a station admitted to an instance, and how a station's use ends. They are laid out in six parts that can be reordered or switched off individually.
- **The shipped imprint asks to be filled in rather than edited.** It carries placeholders for the operator's name, address, phone number, email address and the person responsible for content, so an instance is ready once those values are entered. A placeholder left empty stays visible in the text instead of leaving a blank line. New operator setting: `api.placeholderFile`.
- **A document written by a lawyer can be taken over as it is.** Under Settings → Legal a document is imported as a file or pasted as text: Ember cuts it into sections, takes the numbering out of the headings and turns references like "§ 12" into links to the section they mean. Numbers that match no section stay untouched and are listed before anything is saved.
- **The terms number themselves.** Paragraph numbers are assigned when the document is shown, so switching a section on, off or into another position renumbers the whole document and every reference in it. A reference whose section is gone is marked in the text instead of pointing nowhere.
- **A section for the email provider is ready to switch on.** Privacy policy and terms of service ship a section describing the service that sends the email, switched off until an instance fills in the provider, its address, its server location and how long it keeps delivery logs.
- **Legal documents can start from the shipped templates.** Under Settings → Legal, a section of the document Ember ships can be loaded into the editor - one at a time or all at once. A section of the same name is replaced, everything else stays as it is, and nothing is written until you save.
- **You decide what stays in your browser, group by group.** Alongside the technically required values there are now two groups you allow or refuse separately: what individual features remember, and what your view settings remember. The choice is offered with the consent and can be changed later under Account → Data & account; taking a group back deletes its values at once.
- **Privacy policy and terms are never blank.** If an instance has no documents of its own, the pages serve the ones Ember ships instead of an error, and the shipped set is laid down where the instance actually reads its documents from.
- **The section on browser storage cannot fall out of date.** It is generated rather than written, so it can only be shown, hidden or moved. Both privacy policy and consent text pick it up, and a change to it prompts for consent again like any other change.
- **The wiki only offers what you may actually do.** Editing, deleting and creating appear where your permission allows them, an entry you may only read is marked as read only, and a file you may only read names the folder that decided it. Existing stations notice nothing until they set their first permission.
- **Answers to registration questions are complete for the organisers.** Whoever may edit the event sees every answer including the notes, plus totals per question: numbers are added up and choices counted per option. A question can also be marked as belonging to the organisers, in which case it is neither asked of members nor visible to them.
- **The public calendar of a station opens.** Visiting it shows the station's dates, and the subscription link for a calendar application is offered beside them.
- **A station's public pages arrive complete.** The station name, its menu and its blog, wiki and calendar come with the page the server sends, so search engines and link previews see them.
- **Public pages arrive complete.** The station directory and the imprint, privacy and terms pages carry their content in the page the server sends, so search engines and link previews see it. Visitors reach the same pages as before, a moment sooner.
- **Files shared by partner stations open.** A shared file in the wiki opens like one of your own, both from the file list and from a search result, instead of only offering a copy. Text and Markdown files show their content and take comments; other formats still have to be copied into your station first.
- **Question catalogues and test sheets shared by partner stations open.** A shared question catalogue shows its categories and question count, a shared test sheet its sections and points. Both can still be copied into your own station from the page.
- **Wiki files save as PDF.** Markdown and text files can be downloaded as a PDF carrying the station name and logo - from the file, from the file list, from a file a partner station shares, and from a page on the public wiki. Headings, lists, tables, quotes and code blocks are kept; images are replaced by their description.
- **Tile and list view of the wiki offer the same actions.** Removing a favourite is available in both views, and the buttons on every entry name what they do.
- **Guardians hand out access to the members in their care.** Under Profile → Managed profiles a guardian sets the email address of a member they look after and switches signing in on or off. Allowing it sends the invitation to set a password; refusing it ends the sessions that are open, and a new address does the same.
- **Email falls back to another provider instead of getting stuck.** An instance can list further providers after its first one, each with the number of attempts it gets before the next takes over. A message the receiving side refuses because of the relay itself - a sending address on somebody's block list, for instance - moves straight to the next provider rather than being tried against the same refusal.
- **Ember learns whether an email actually arrived.** A mail provider only confirms that it took the message; what happens afterwards - delivered, bounced, blocked - is now reported back and recorded against the email. Under Settings → Mailing there is an address to paste into the provider (for Brevo under Settings → Transactional emails → Webhook), and Ember generates the key it contains itself.
- **The language of system emails is set for the whole instance.** Under Settings, an operator picks the language emails are written in for accounts that belong to no station - self-registration and the administrator created at first start, which were written to in English whatever the instance wanted. Accounts created from a station keep that station's language.

### Security

- **Guardians only see the profile changes of their own children.** The change list, the pending overview and the acknowledgement of a change are limited to the members a guardian manages; reviewing the whole station stays with the permission meant for it. Nothing changes for anyone holding that permission.

### Changes

- **One menu for the actions on a wiki entry.** Editing, downloading and deleting an entry sit in a single menu instead of a row of icons. An entry offering only one action keeps that action as a plain button.
- **Quiz and examinations are named for what a station uses.** The shared menu entry reads "Quiz & Prüfungen" while both are switched on, and "Quiz" or "Prüfungen" when only one of them is. With both in use, the quiz pages and the examination pages sit in a section each instead of in one list of five.
- **Shared wiki needs matching versions.** Partner stations still on the previous version pause wiki sharing until both sides have updated. Every other federated feature keeps working in the meantime.

### Fixes

- **Members find the forms they are meant to fill in.** The forms page lists what the station has opened to them instead of showing nothing at all.

- **Editing a procedure saves.** Changing the name, description, due date or visibility of a procedure keeps the change.
- **Choosing a station leads somewhere.** Picking a station opens the page that was asked for instead of returning to the station picker, also after a long break and when the link carries a station of its own.
- **Outstanding tasks appear after a long break.** Coming back to a station shows the forms and tests still to be completed instead of passing them by.
- **The administration area stays shut without the rights for it.** Opening an administration page without instance administration rights leads back to the station instead of showing a panel where nothing works.
- **The sidebar control for narrowing the menu stays on desktop.** It no longer appears on phones, where there is nothing to narrow.
- **Applications for a new station can be decided again.** The list shows the applications waiting for a decision, each with its accepting and rejecting buttons and its actual state.
- **A new instance starts with legal documents in place.** Privacy policy, terms of service, consent text and imprint are laid down on first start in German and English. A language that already holds a document keeps exactly what is there.
- **Members see the events of their station.** Opening the events page shows the station's events for everyone, not only for those who also record attendance.
- **The registration list of an event loads.** Opening an event and switching to its registrations shows who has signed up.
- **Question catalogues shared by partner stations appear again.** The catalogue list shows what partner stations share instead of leaving the shared section empty.
- **Filtering by partner station works across search and lists.** Picking a partner station in the wiki, catalogue or test sheet filters matches the entries from that station.
- **Switching off quiz or examinations clears the menu.** A station that switches off one of the two no longer keeps its pages in the sidebar.
- **The member import reports what it did.** Finishing an import shows how many members and helpers were created, how many were linked to a group and how many profile fields were filled, plus anything the import had to point out - instead of an empty page.
- **Chosen files are actually uploaded.** Picking a file - a wiki attachment or original, a folder icon, an avatar, a question or member import - sends the file itself, so the upload completes instead of failing as though no file had been chosen.

## v26.11.7

### New Features

- **Sortable and filterable item lists.** The item tables on the inventory detail and edit pages can show custom fields as columns, sort by any column, and filter by specific values - including by source and assignment state (assigned, not assigned, in storage, not in storage). A column picker shows or hides additional columns.
- **Custom fields when adding items.** The add-item dialog fills in the inventory's custom fields directly, and number fields check their allowed range while typing.
- **Help articles for the setup assistant.** Every step of the station setup assistant has its own help article, reachable from the help center menu and the search box.
- **A help article for every page.** The pages that still had no guide - event templates, a single news article, an inventory item, the answer generator for choice questions, the partner-station views and the reported-problems page - now have one, and every article in the help center is searchable from the menu.
- **Separate help articles for procedures.** The procedure list, the editor, the detail page and the templates each have their own article instead of sharing one general page.

### Changes

- **Federation compatibility is checked per feature.** When two connected stations run different versions, only the features whose data exchange actually changed are paused instead of the whole partnership - everything else keeps federating. The partner page shows which features are paused, and they resume automatically once both stations run the same version.
- **No size placeholder for unsized items.** Item lists and member inventory pages leave the size empty for items without sizes instead of showing a one-size label. Size transitions in exchange and procurement views are unchanged.
- **Item actions in one menu.** The action buttons on each inventory item row are collected in a single menu with labelled entries.
- **Custom item fields are easier to set up.** The technical key and the values of selection options are suggested automatically from the entered names, and fields can be reordered by dragging them (on phones, with up and down arrows).
- **One item edit dialog everywhere.** Editing an inventory item from the edit page now opens the same dialog as the detail page, including custom fields, storage container, and ownership. Custom field values are kept when saving.
- **Confirmations use the app's own dialog.** Deleting a file tag or folder, unassigning an item during a check, and handing over an item another member still holds all ask in a styled dialog instead of a plain browser prompt.
- **Number fields in attendance can have a default.** A number field on an attendance session takes a default value like every other field type, entered as a number rather than as text.

### Security

- **Boards you cannot see stay hidden.** Ticket comments, checklists, links, labels and history on a board you have no access to are no longer readable, and such a board now answers exactly as a missing one so its existence cannot be probed. Being unable to edit a board you can see is still reported separately.

### Fixes

- **Public blog article links work.** Opening a single article from a station's public blog loads the article instead of failing.
- **Reordering tickets on a partner's board works.** Dragging a ticket within a lane on a board shared by a federation partner saves the new order.
- **Creating custom item fields works.** Adding a custom field to an inventory saves correctly for every field type, including selection fields with options.
- **Custom item field values are kept.** Values entered for an item's custom fields show up again after saving, and editing an item's name, identifier, or size no longer clears them.
- **Opening a station loads it completely.** Picking a station on the cross-station overview reliably shows that station's profile and menu instead of occasionally returning to the overview or showing an empty page. Links from emails and feeds that point into a specific station open in that station.
- **A clear message when session data cannot be loaded.** If loading the session fails, an error message with a retry button appears instead of an empty page with a bare menu.
- **Forms and polls on public pages can be submitted.** A form or poll placed on a public page shows the consent checkbox and accepts the submission.
- **Contact form submissions open.** The submissions view for a contact form on a page lists the received responses.
- **Guardian names appear on waiting list entries.** The guardians of a waiting list applicant show their first and last name instead of a dash.
- **Attendance field entries save immediately.** Yes/no, date, selection and member fields in an attendance session are stored as soon as they change, rather than after a short delay.
- **Editing a form response works after new questions are added.** Opening a submitted response shows every question, including ones added after the response was sent.
- **The public waiting list and public blog switches are saved.** Turning either on or off under Station → Federation keeps the setting.
- **Replacing a presentation file works.** Uploading a new version of a presentation in the wiki replaces the stored file.
- **Saved member filters apply reliably.** Applying a saved filter on the member list works even when it was saved for a tab that is no longer available.
- **Ordering questions in quiz training keep all their items.** Moving an entry in an ordering question no longer leaves a blank item behind.
- **The feed notification switch shows its real state.** The feed channel under Account → Notifications reflects whether it is actually enabled.
- **Attendance help pages open with the help center menu.** The attendance, attendance settings and attendance settings editing help pages show the help center navigation.
- **Public station pages show their title in the header.** Pages under a station's public area display the page name in the header bar.
- **The relocation notice highlights its menu entry.** Opening the page that announces a station's move marks the matching menu entry as active.
- **Comments on a partner's wiki article can be deleted.** Removing your own comment on an article shared by a federation partner completes instead of failing.
- **Notifications for comments on partner news reach the right members.** Replies and mentions on a news article shared by a federation partner are delivered to the members of the station that owns the article.
- **Wiki search accepts any input.** Searching for text made only of punctuation returns no results instead of failing with an error.
- **Link previews stay clean when a page cannot be reached.** A link added to a wiki article keeps its address as the label instead of picking up the title of an error page.
- **Uploads with unusual file names are accepted.** Files whose name is missing or whose extension is written in capitals are recognised by type instead of failing.
- **The public forms and polls pages show their own titles.** Both pages display their own name in the header instead of the general forms title.
- **Reordering board checklist items and partner board tickets works.** Dragging a checklist entry into a new position on a board ticket is saved, and so is moving a ticket within a lane on a board shared by a federation partner.

## v26.11.6

### Changes

- **Faster barcode recognition.** The scanner camera records at a higher resolution and keeps focusing continuously, so QR codes and barcodes sharpen and are recognised more quickly.

### Fixes

- **The scan button only opens the scanner.** Tapping the scan button inside an add or edit dialog starts the camera without saving the dialog in the background, so no more entries are created with an empty code.
- **The camera turns off when scanning is cancelled.** Closing the scan dialog while the camera is still starting releases the camera immediately instead of leaving it running in the background and disturbing the next scan.

## v26.11.5

### New Features

- **Add several items to a storage container at once.** The scan button on the storage container page becomes an add button that opens a dialog to scan barcodes or search items by name or code, optionally showing only items without a storage place. Multiple items can be selected and placed in the container together.

### Changes

- **Filter the problem log by level.** The problem log in the admin area offers error and warning filter buttons, and acknowledging entries updates the list in place without a reload.
- **Member permissions show where they come from.** When editing a member, permissions already granted by the member type or one of the member's groups appear pre-selected and locked, labelled with their source. Selecting the station administrator permission marks all other permissions as granted.

### Fixes

- **All listed permissions can be granted.** The item hand-out, storage location, form submission, poll result and checklist permissions can be enabled in the permission picker.
- **Opening a station no longer bounces back to the overview.** Picking a station on the cross-station overview reliably lands on the station dashboard instead of occasionally returning to the overview right away.
- **Startup cleanup sweeps run reliably.** The orphaned-account sweep and the stale-transfer cleanup run on every server start instead of logging a warning and being skipped.

## v26.11.4

### Security

- **Visitors only see publicly listed stations.** The station directory at /discovery shows instance-visible stations and stations with public content only to signed-in users; without signing in, only stations that opted into public visibility appear.

### New Features

- **Send a test email from the mail settings.** The station mail settings and the instance mail settings offer a "Send test mail" button that delivers a real test message to your own address, so delivery can be verified end to end.

### Changes

- **Start page links to the demo when sign-up is closed.** On instances where station registration is disabled and a demo address is configured, the start page's main button opens the demo instead of the station application. Without a demo address it keeps pointing to the self-hosting guide.
- **Inviting a member creates the account right away.** Invited people appear in the member list immediately and can be assigned to groups, events and attendance before their first sign-in; the invite email asks them to set a password.
- **Invites to existing accounts join the station.** Inviting an email address that already belongs to an account adds that account as a member of the station instead of failing.
- **Pending invites convert on upgrade.** Invitations that were not yet accepted become member accounts during the upgrade and the previous acceptance page is removed; such members can be sent a fresh password link via the resend button in the member list.
- **Member list shows when a setup link expires.** For members who have not set their password yet, the pending marker shows until when the emailed setup link is valid.

### Fixes

- **Station applications confirm only after submitting.** The application page at /apply shows the form first and the "application received" confirmation only once an application has actually been sent.
- **Pages open in the configured theme.** Public pages paint in the instance's configured theme from the first moment, without briefly flashing the stock colors. The server-side theme also respects the `NUXT_BACKEND_URL` variable, so it works on installations that only set that one.
- **The location map shows its pin.** Picking a station address on the map during station setup or in the station settings shows the draggable pin again.
- **Every permission has a readable name.** The permission picker shows proper German names and descriptions for the checklist, item hand-out, storage location, form submission and poll result permissions instead of raw technical keys, and the checklist group shows its own icon.
- **Page titles follow navigation.** In the station and admin areas, the browser tab title and the page heading with its description update when moving between pages, not only after a full reload.

## v26.11.3

### New Features

- **Step-by-step mail provider guides.** The help center has a dedicated page for each supported mail provider - Brevo, RapidMail, Sweego and Twilio SendGrid - that walks through creating the SMTP credentials and shows which fields to fill in. The mail settings help articles link to them.

### Changes

- **Bundled database upgraded to PostgreSQL 18.** The compose files now mount the database volume at `/var/lib/postgresql` as the new version requires. Existing installations must migrate their data when upgrading, for example with a dump before and a restore after, because the old data directory format is not compatible.
- **Emails wait for mail setup instead of being lost.** On an instance without a configured mail provider, sign-up, invite and password emails stay queued and are delivered automatically once the mail settings are configured. Before, such emails were only written to the server log.
- **Mail settings adapt to the chosen provider.** The mail forms in the admin area, the station settings and the station setup show each provider's own fields with matching labels and guidance - Brevo asks for the account login email and an SMTP key, RapidMail and Sweego for their generated SMTP credentials, Twilio SendGrid only for an API key. Failed connection tests explain which credentials the provider expects.

### Fixes

- **Admin help articles are reachable from the help sidebar.** The admin help area mirrors the admin navigation with sections for settings including mail and security, two-factor, monitoring and developer tools, so articles like the mail settings help show up in the sidebar again.
- **Admin help pages stay in the admin help area.** The help pages for security settings, two-factor and storage monitoring open with the admin help navigation instead of switching to the station help center.
- **Seeded demo forms keep their question settings.** Choice, date and Likert questions on demo instances carry their answer options and scales again instead of falling back to empty settings.

## v26.11.2

### Security

- **Visitor addresses can no longer be forged behind a proxy.** When the server runs behind a reverse proxy or Cloudflare (`network.trustedProxies`, `network.cloudflare`), the visitor address used for rate limiting and security logs is taken from the nearest hop that is not a trusted proxy, so forwarded-address headers sent by the visitor themselves are ignored.

### Fixes

- **Problem monitoring shows timestamps and stacktraces.** Entries on the admin problems page show their first and last occurrence time and the full stacktrace of the recorded error again instead of an invalid date and empty details.
- **Setting a station manager works for stations without one.** Entering a manager email when editing a station in the admin panel invites the account if it does not exist yet and grants it station administrator access, also when the station had no manager before.
- **Everyone can edit their own name and email.** Changing your own first name, last name and email address on the account's profile page works for every signed-in user, without needing the member edit permission. Email changes still take effect only after confirming the link sent to the new address.
- **Remote-storage credential key generates itself.** A production install with a blank `storage.credentialEncryptionKey` writes a fresh key to the config on first start, so station-supplied storage credentials can be encrypted without manual setup.

## v26.11.1

### Security

- **Stricter cross-station isolation.** Every station-scoped resource - pages and their files, forms and responses, events and registrations, members and their profile data, notes, quiz catalogs and attempts, inventory, attendance, waiting lists, wiki documents and boards - is now checked to belong to the signed-in user's own station before it can be read or changed, closing cases where a resource from another station could be reached by supplying its id.
- **Two-factor sign-in is rate limited.** Repeated two-factor and step-up attempts are throttled per account and per address, and a login's pending two-factor challenge is invalidated after several wrong codes, so a stolen password can no longer be paired with unlimited guesses.
- **Authenticator codes are single-use.** A time-based authenticator code can no longer be used more than once within its short validity window.
- **Password resets clear remembered devices.** Resetting a password, and removing a second factor, now revoke every "remember this device" entry so a saved device can no longer skip the two-factor prompt afterwards.
- **Setting up two-factor asks for your password.** Enrolling the first authenticator app or security key now requires confirming the account password, so a stolen browser session alone cannot add its own second factor.
- **Shorter password-reset links.** Self-service password-reset links now expire after one hour, configurable via `auth.resetTokenHours`; operator-issued invites and admin resets keep their longer window.

### Changes

- **Station logos are raster images served at size.** A station logo upload accepts PNG, JPEG, WebP or GIF, and each place that shows the logo receives an appropriately sized copy instead of the full-resolution file, so pages load lighter. SVG uploads are no longer accepted.

### Fixes

- **Event access restrictions keep their match mode.** Choosing whether an event's user-type, group and tag conditions must all match or any single one is enough now persists when the event is saved.
- **Blank profile fields when adding a member.** Custom profile fields without a default value start empty on the new-member form.

## v26.11.0

### New Features

- **Admin overview page.** Administrators land on a real "needs attention" panel at Admin → Dashboard → Übersicht with tiles for failed and stuck emails, pending station applications, stations still in setup, unverified accounts, open federation requests, unreachable discovery peers and open problem reports, plus short lists of the most recent applications and problem reports. Tiles turn green when the count is zero and jump straight to the relevant admin page on click.
- **Admin statistics with charts.** The statistics dashboard now shows daily new-session activity for the last 30 days, a top-ten-stations-by-member bar chart, and pies for email verification and station setup progress alongside the existing tiles.
- **Form list redesigned as tiles.** The station's form list now shows each form as a tile with its status, response count, title and description. Each tile also shows when the form was created and when it last saw activity (either an edit or a new response), and the list can be sorted by last activity, creation date, or title, in either direction. Clicking a tile opens the form - the editor for drafts, analytics for everything else. Publish, close, edit, analytics and delete actions live in a context menu in the tile's upper-right corner.
- **Outstanding members on required-form analytics.** When a form is marked as required, its analytics page lists the eligible members who have not submitted a response yet, so chasing the missing ones is a glance away.
- **Checklists for member follow-up.** Managers can build a list of yes/no questions, pick a member set by user type, group, tag or by hand, and tick each member off as they finish each step. The list overview shows one tile per checklist; on a phone the detail view switches from the wide matrix to a per-member card so every column is readable without horizontal scrolling. Member rows are listed alphabetically by name, and the search bar at the top of the matrix jumps straight to a member as you type. The add-members picker is also sorted alphabetically. Each cell takes an optional note with full history of every change, and the note text shows directly in the matrix next to its toggle. The list's name and description stay editable after creation, columns can be reordered by drag-and-drop or with up/down arrows in the edit dialog (the arrows also work on touch), and a new column lands at the position the manager picks. The list can be refreshed later to pull in newly-matching members, individual members can be added or removed by hand at any time, and the matrix exports to CSV for spreadsheet work or to a printable PDF that carries the station logo and name in a compact running header, uses drawn checkboxes instead of emoji, and follows the station language. Access splits into a read-only permission for staff who only need to look, and a manage permission for the rest.

### Changes

- **Consistent page headers across the app.** Every page now shows its title in the top header bar exactly once - duplicated in-page titles and pages missing a header title are both gone. Applies to the whole admin panel, station manage, station federate, requirements, checklists, quiz, procedures, boards, pages, protocols, lost-and-found and every other station and helpcenter view.

### Fixes

- **Landing page no longer kicks signed-out visitors to the login form.** Arriving at the home page with a stale or expired session in the browser silently clears the dead session and stays on the public landing page instead of redirecting to login.
- **Saving form questions with type-specific settings works again.** Rating, choice, ranking, and Likert questions that carry their own configuration now save without the request being rejected.

## v26.10.2

### New Features

- **Self-registration for member fields on an event.** Member fields on an event can be marked so any eligible station member can put themselves into the slot without the event-edit permission. Single-value fields stay with whoever claims the slot first and only that person can free it again; list fields let members add or remove themselves. Member fields can also be restricted by user type or tag in addition to groups.

### Fixes

- **Traffic recorder no longer log-floods after a station is removed.** Per-station traffic deltas whose station id no longer exists in the database are folded into the instance-global bucket on the next flush and the id is remembered for the rest of the process so subsequent hits skip the failing insert directly. The traffic worker previously logged the same foreign-key violation every flush interval forever.

### Changes

- **Batch event creation loads from an event template.** Picking an event template in the batch creator copies the template's title, description, category, registration toggles, and field set into the form so every event in the batch starts from the same preset. The separate "field layout" feature it replaces has been removed.
- **Member list flags accounts pending setup.** Members whose account has not yet been signed into for the first time show an hourglass icon next to their name in the member list, and managers see a paper-plane button to resend the password-setup email without having to step through the user themselves.
- **Mail relay failures retry indefinitely.** Emails that fail because the relay was unreachable, timed out, or returned a transient error are no longer marked failed on the first attempt - they stay queued and the email worker keeps retrying every ten seconds until the relay accepts them again. Permanent failures (rejected recipient, bad credentials) still mark the row failed so an operator notices.
- **System mails follow the station's language.** Accounts that were created from a station - through an invite, application acceptance, waiting-list registration, member import, or cross-instance import - receive verification, password-setup, password-reset, two-factor-reset, and email-change notifications in the language configured for that station. Accounts from self-signup still default to English.
- **Mail settings validated and clearable.** Saving the instance-wide or per-station mail configuration now runs a live connection test against the configured provider before persisting; the save is rejected with the actual server error if the test fails. A new clear action wipes either configuration back to the unset state.

## v26.10.1

### New Features

#### Station setup walkthrough

- **Setup wizard at /station/setup.** Administrators of a freshly-created station land on a guided walkthrough that covers the address and pin on the map, module selection, member-type permissions, optional member groups, the station's own outbound mail relay, branding, federation visibility (public by default), a first event, an initial wiki page, and member invites. The standard sidebar shows the steps with check marks for what is already done.
- **Pinned setup checklist on the dashboard.** While any step is still open, the dashboard shows a checklist with direct links into the wizard. It disappears once an administrator clicks the finish page to mark setup complete.
- **Member invites by email.** Administrators can invite people by email from the wizard or from the regular members screen. Each recipient gets a single-use link, lands on /invite/<token>, sets a password, and joins the station without the administrator having to create an account first. Invites carry the recipient's name, member type, optional group, and optional guardians; pending invites can be revoked.
- **Roster CSV import in the invite step.** The invite step hands off to the existing member-import screen with full column-mapping (name, email, groups, guardians, profile fields) and preview, then lands back in the wizard once the import is done.

### Changes

- **Waitlist emails go through the instance mail relay.** Verification, registration confirmation, confirm-reminder, and removal-warning emails for the public waiting list now route over the instance-wide mailbox just like account verification and password-reset emails. Stations no longer need their own mail relay set up for these to arrive, and the per-station daily and monthly send caps no longer apply to them.
- **Cross-instance transfer ships less data.** Transferring a station no longer copies the smaller resized renders of every page image. Only the uploaded original travels and the destination rebuilds the resized set locally, so image-heavy stations move in a fraction of the previous bandwidth.
- **Page image storage roughly halved for new uploads.** Each page image now keeps the uploaded original plus a WebP rendition at each configured width. The redundant original-format resizes are no longer generated; existing stations keep their old files until those images are re-uploaded.
- **Transfer progress shows a stable file total.** The per-category file count on the transfer progress page now reflects the full number of files up front instead of climbing as new pages of work are discovered.
- **Two uploads at a time in the page files browser.** Dropping a batch of files into the page files browser uploads two in parallel instead of strictly one after the other, roughly halving the wall-clock time for typical batches.
- **Storage reconciliation also removes orphan files.** The daily reconciliation now deletes files on disk whose owning record is gone (page files, wiki files, lost-and-found, quiz question, and wiki folder icons), so deleted content no longer keeps consuming disk space until the station is rebuilt. Knowledge-base inline images and board attachments are intentionally left alone for now.
- **Deleting a station also removes accounts that have nothing else to belong to.** When a station is deleted, accounts that were only connected to that station and are not instance administrators are removed alongside it. The same cleanup runs when a cross-instance transfer fails part-way, so half-imported accounts are no longer left as ghost rows.

### Fixes

- **Cross-instance transfer carries members without email.** Applicants too young to have an email address (for example youth registered by a guardian through the waiting list) now arrive on the destination station along with the trial-membership and waiting-list entries that pointed at them. Previously every member without an email was silently dropped together with the trial entry that referenced them.

## v26.10.0

### New Features

#### Inventory Storage and Custom Fields

- **Storage containers.** Every room, shelf, drawer and box is a container that can hold items and other containers, nested as deeply as the operator needs. Containers are reached from a new Station → Inventar → Lager entry, can be searched and resolved by scan, and each item carries its container path as a clickable breadcrumb on the item detail page.
- **Custom fields per inventory.** Each inventory now defines its own extra fields with one of five types - date, dropdown, text, number with optional unit, or yes/no. Managers add and reorder them in the inventory editor; the inputs then show up on the item form and the values are persisted alongside the item.
- **Container check workflow.** A new Station → Inventar → Prüfung → Behälter-Prüfung flow walks the items expected in a chosen container, scan by scan. Items are confirmed, marked missing, or flagged lost; items the operator finds but the system did not expect for the container are collected separately. A toggle extends the walk to every nested container.
- **Dedicated assign-and-return page.** A new Station → Inventar → Zuweisen page lets a station member with the new "Inventar zuweisen" permission pick a recipient and then scan items in sequence - each scan assigns the item, scanning an already-assigned item with the same recipient selected returns it. The permission is off by default for every role; the station owner grants it explicitly to whoever runs equipment handover.
- **An item is either with a member or in storage, never both.** Assigning an item to a member clears any container it was placed in; placing an item in a container ends the open assignment. The database enforces the same invariant so no path can leave an item in a halfway state.

#### Pluggable Storage Backends

- **Choose where uploaded files live.** A new backend layer lets the instance keep stored files on local disk (the default) or push them to an SMB share, an SFTP server, or any S3-compatible object store (AWS S3, MinIO, Backblaze B2, Wasabi, Hetzner Object Storage, Cloudflare R2). Operators pick the instance-wide default from Admin → Monitoring → Storage → Backend; remote backends talk their protocol directly, with no kernel mount, FUSE, or container privileges required.
- **Per-station backend overrides.** A station manager can point their own station at a private S3 bucket, SMB share, or SFTP host from Station → Manage → Storage → Backend without instance-admin involvement; credentials are entered in the form, stored encrypted at rest, and a "test connection" button probes them before any change is applied.
- **One-shot migration when the backend changes.** Applying a new backend probes the target, copies every existing file over, and only then flips the active backend in one step - there is no half-migrated state where the configuration points at one backend and the bytes still live on another. A failed migration leaves the previous backend authoritative.
- **Stations on their own backend skip instance quotas.** Once a station is using its own remote backend, the instance-side total, per-page, per-image and per-file caps no longer apply and the quota bars on the storage dashboard hide behind a badge marking the station as using its own backend.
- **Backend audit log.** Every backend create, update, delete, probe, rejection, and migration event is recorded with the actor (account or system), station, and outcome. Visible per station under Station → Manage → Storage → Backend → Audit and instance-wide under Admin → Monitoring → Storage → Audit.
- **Cross-instance station transfer.** A station can be exported from one instance and imported on another in a single flow. The source flags the station read-only for the duration with a banner naming the destination, refuses writes with `503 Service Unavailable`, streams the database rows, stored files, and account avatars over a signed channel to the destination, and clears the flag when the operator aborts.
- **Help articles for the new flows.** Help center entries cover the instance-wide backend swap, the per-station backend picker, and how to read the audit log.
- **New operator config** - `storage.credentialEncryptionKey` (env `STORAGE_CREDENTIAL_ENCRYPTION_KEY`), the AES-256 key used to encrypt station-supplied remote-backend credentials before they hit the database. Required once any station opts into self-service remote storage; auto-generated on first boot in a fresh install.

### Changes

- **Inventar sidebar reorganised.** The Inventar group label itself now opens the inventory overview, Lager is a new top-level entry alongside it, Prüfung splits into Mitglieder-Prüfung and Behälter-Prüfung, and the existing Tausch, Beschaffung, Benötigt, Ausleihe and Inventare entries fold into a new Verwaltung subgroup so the group does not run long.
- **Help center sidebar always expanded.** The help center sidebar no longer inherits a collapse preference from the dashboard. It stays full-width on desktop so articles remain reachable by title.
- **Flyout menus on the collapsed sidebar.** With the desktop sidebar collapsed to its icon rail, hovering or keyboard-focusing a group icon now opens a floating menu showing the group's label and every nested entry, so all destinations stay reachable without first expanding the rail. Nested subgroups chain into further flyouts and badges stay visible on the rail when the menu is closed.
- **Pflichttest toggle in the test builder.** Test managers can now flag a quiz as Pflichttest the same way forms have always offered Pflichtformular. A required test surfaces on the post-login requirements page until the member has submitted an attempt, and the "Starten" button drops them straight into the test runner.

### Fixes

- **Saving a Pflichtformular sticks.** Toggling Pflichtformular in the form builder and saving now persists the flag instead of failing the request.
- **Required test button starts the test.** The button next to a required test on the requirements page opens the test runner directly; it previously dropped you on the test's read-only detail page.
- **Deep links survive multi-station login.** A notification or shared link to a station-scoped page now routes through the cross-station picker when the account belongs to several stations: the original destination is preserved and the picker continues to it after a station is chosen. Notification and feed links also carry the owning station so a single-click sign-in lands directly on the right station.
- **First-login onboarding leaves deep links alone.** Following a notification on first login no longer redirects to the dashboard halfway through; the onboarding tour waits for the next direct dashboard visit.

## v26.9.1

### Changes

- **Legal documents grouped under one directory.** The default paths for the privacy policy, terms of service, consent text and imprint now live under `data/documents/<type>/` instead of four separate top-level directories. Operators upgrading must move existing content into the new layout, or set `privacyPolicyDir`, `tosDir`, `consentDir` and `imprintDir` in `conf.yml` to the existing paths.

### New Features

- **Barcode and QR scanning for inventory.** A scan button next to every internal-id field opens the camera (rear camera on phones, webcam on laptops) and resolves printed Code 128, Code 39, QR, Data Matrix, EAN and UPC labels to the item's internal id. Available when creating or editing an item, on the inventory search bar, when assigning items to a lending request, and in the rapid inventory-check mode - where the modal stays open in continuous mode so you can sweep a pile of returning items. Decoded values are normalised (uppercased, trimmed) and the same normalisation is applied to hand-typed ids so they always match.

### Changes

- **Login without station membership.** Any account with a verified e-mail can now sign in. Administrators land on the admin panel, non-admin users without any station membership land on the Account area; the station overview still gates per-station features behind a station selection.
- **Admin panel button always reachable.** The shield button that opens the admin panel now shows on the cross-station overview, the Account area and the station dashboard whenever the signed-in user is an administrator and isn't already inside the admin panel.
- **Header unified across views.** The cross-station overview, account pages and station panel use the same avatar menu and station-panel button. The station-panel button is only shown when the user actually has a station to switch to.
- **Login returns you where you started.** A login that requires two-factor verification now carries the original destination through the verification step, so you land back on the page you originally tried to open.
- **Member type list ordered by role power.** The member-type dropdown now lists *Manager* first, then *Team*, *Guardian*, *Member*, *Trial* - top-down by responsibility instead of alphabetically.
- **Data export button labels what it does.** The Account → GDPR download button now reads "Download the full data export as a ZIP" and the per-managed-member variant names the person. The page text spells out that the archive covers every station the account belongs to.
- **Trusted devices section translated.** The trusted-devices block on the security page now shows a localised title, description, empty state and column labels.
- **Demo login shows station-less accounts above the tabs.** In demo and dev mode, accounts that don't belong to any station (the demo administrator) appear at the top of the login picker instead of in their own tab.

### Security

- **Guardians can only be attached to members and trial members.** Adult member types (Team, Manager, Guardian) no longer accept a guardian assignment, on the relations tab and on the server.
- **Self-lockout protection on permissions.** A user can't remove their own permissions through the member editor, and the station owner can't have the Station Administrator permission revoked.

### Fixes

- **Wrong permissions after login.** Switching accounts or logging back in after a stale session no longer resolves permissions against the previous account's station. Single-station accounts go straight to the station, multi-station accounts to the picker, and the picker is the only way to enter a station context with full permissions.
- **Station button in the cross-station header.** The button no longer opens the station panel with the wrong station selected; it routes through the picker when no usable station is stored, and selects the only station automatically when there is exactly one.
- **Dashboard crashes with a stale station.** Hitting the dashboard with a station that the current account isn't a member of no longer crashes feed-status, notifications or exchange list calls; the dashboard sends you back to the picker instead.
- **Station Administrator back in the permission picker.** The Station Administrator entry reappears in the per-member permission list when the member's user type already grants it, so it can still be toggled.

## v26.9.0

### New Features

#### Account Settings Hub

- **New Account area.** Profile picture, name, e-mail, password, two-factor, theme, active sessions and GDPR / account deletion are collected on a dedicated set of pages that apply to the user, not to a single station membership.
- **Avatar menu in the header.** An avatar + name button replaces the standalone logout icon. Clicking it opens a dropdown on desktop or a slide-in drawer on mobile, with entries for Account settings and Logout.
- **One profile picture per account.** A user's avatar now follows them across every station they belong to. Existing avatars are not migrated - re-upload once after the update.
- **Station profile slimmed down.** The station-side profile page keeps only the station-specific fields and the incomplete-fields nudge; name, e-mail, password, two-factor, theme and sessions are managed from the new Account area, with a link left in their old spot.

#### Instance Security Configuration

- **Security settings split.** Settings → Security is now a hub linking to three subpages: *Tokens & Sessions* (session and token lengths, token pepper), *HIBP* (breach-check), and *Two-Factor* (toggle, encryption key, TOTP / backup-codes / WebAuthn parameters, per-user-type policies). Every field has an inline description.
- **Two-Factor Management section.** Operational tools (per-account reset, audit log) live under a dedicated sidebar entry, separate from the configuration subpage.
- **Auto-generated secrets.** Missing `tokenPepper` and 2FA encryption key are generated on first boot and written to `config.yaml`, so a fresh production install boots without manual secret setup.

#### Two-Factor Authentication

- **Authenticator apps and security keys.** Users can enrol a TOTP authenticator app (Google Authenticator, Authy, …) by scanning a QR code, and register one or more FIDO2 / WebAuthn security keys (Yubikey, platform authenticators, …) with a name of their choosing. Setup, rename, and removal all live under the new Account → Security page.
- **Backup codes.** Ten one-shot recovery codes are issued the first time a user enrols a second factor and shown once. The user can regenerate the set at any time.
- **Login flow.** When an account has a second factor configured, password login asks for the code or security key on a dedicated verification page before the session is created. A "Remember this device" option skips the prompt on the same browser for up to 30 days (configurable).
- **Sensitive actions ask for a fresh confirmation.** Password change, removing or adding 2FA factors, regenerating backup codes, logging out all other sessions, role / permission changes, federation pairing or sharing edits, and instance-config changes now require a recent second-factor confirmation. The user is shown an in-page modal that resumes the original action on success.
- **Trusted devices panel.** Lists every device the user has marked as trusted with last-seen and expiry, and offers per-device revoke and revoke-all.
- **Audit trail.** Every enrolment, removal, login verification, step-up confirmation, backup-code use, trusted-device add or revoke, and admin reset is recorded per account.
- **Admin panels.** Station admins get a Security entry under Manage to require 2FA per user type, see who has set it up, and reset a member's 2FA. Instance admins get the same controls instance-wide under Settings → Security → Two-Factor plus a dedicated Two-Factor Management entry for account reset and the full audit log.
- **Demo mode.** Security-key setup is hidden in demo deployments, since demo accounts can't realistically be re-paired with a physical key.
- **On by default.** 2FA is enabled out of the box; the encryption secret is generated automatically on first boot if not configured. Existing sessions stay valid, but mandated user types (instance admins, station managers) are prompted to enrol on next login.

#### Public Form Submission

- **Forms can be posted by visitors without an account.** Every form now has a purpose (contact, poll, …) and can be published as a public page or embedded inside a station page.
- **Spam protection.** Repeated submissions from the same client are de-duplicated without storing the visitor's IP, and a rate limiter caps abuse from any single source.
- **Form analytics.** Per-question aggregates power a poll-analytics view and the contact-submissions inbox, with a matching help-center article.

#### Per-Station Page File Browser

- **Files, folders, and tags.** Every station has a dedicated file browser with folders and tag metadata. The page editor's "browse files" picker walks the same tree, so existing uploads can be reused across pages instead of re-uploaded.

#### Page Editor Cell Types

- **Many new cell types** - callout, quote, divider, spacer, accordion, PDF, file download, countdown, partner stations, stats counter, tabs, achievements, image gallery, wiki article, news teaser, page link, map, address card, member spotlight, hero banner, external link card, blog signup, audio embed, poll embed, forms CTA, code block, member list, and a nested-rows layout primitive that lets cells be split or wrapped in place.
- **Cut, copy, paste between cells**, with a paste-here shortcut in the empty-cell chooser.

#### Public Quiz Teaser

- A public read-only listing of every quiz catalog marked as public.

#### Collapsible Desktop Sidebar

- A desktop-only toggle animates the sidebar from full width to an icon-only rail. The header row (logo + station name) stays; only the top-level icons remain in the nav. Mobile drawer behaviour is unchanged.

#### Trusted-Proxy and Cloudflare-Aware Client IP

- Operators can declare trusted proxies and a Cloudflare flag in the network config, so the real visitor IP is resolved correctly behind direct, Traefik, Cloudflare or Cloudflare → Traefik deployments.
- The bundled Cloudflare IP range list is refreshed automatically on every boot, with the bundled snapshot as a fallback when upstream is unreachable.

#### Shared Search Pickers

- Consistent search pickers for events, forms, members, news, pages, partner stations and wiki articles are reused across the page editor and several other views.

#### Consent Gating for Public Submissions

- **Acceptance recorded with every public submission.** Anonymous form, poll, and waiting-list submissions require a checkbox accepting the current privacy policy and terms of service; the proof is captured at the moment of submission.
- **GDPR-friendly IP recording.** The client IP captured with the proof is truncated before storage - IPv4 keeps only the first three octets, IPv6 keeps only the /48 prefix.

#### Landing Page Rebuild

- **Completely redesigned home page.** The demo / register / hosting calls-to-action render with live config values on the very first paint.
- **Self-hosted fonts.** Bitter and JetBrains Mono ship with the application, so the landing page no longer fetches fonts from Google at runtime.

#### Theme Improvements

- **No more post-hydration flash.** The instance theme - and the station theme on public station pages - is resolved server-side and applied before any client JavaScript runs.
- **Anonymous visitors get the instance default.** A cached per-user theme no longer leaks into a logged-out session or a fresh tab.
- **Public station themes stay scoped.** A station's theme no longer bleeds into the start page after navigating away.

#### Per-Station Traffic Monitoring

- **Traffic dashboards** at Admin → Monitoring → Traffic and Station → Manage → Traffic show hourly ingress and egress bytes plus request counts per station, split into authenticated, unauthenticated and federation traffic. Time window (24h / 3d / 7d / 30d), metric (egress / ingress / requests) and bucket filter are switchable; the admin view adds a per-station leaderboard.
- **HTTP responses are gzipped by default** for text-shaped content (JSON, HTML, CSS, XML / RSS / Atom, SVG, plain text, ICS feeds). Binary uploads stay untouched.
- **New operator config** - `metrics.trafficEnabled`, `metrics.trafficRetentionDays`, `metrics.trafficFlushIntervalSeconds`, and `api.httpGzipEnabled` / `api.httpGzipLevel` / `api.httpGzipMinSizeBytes` for the gzip tuning.

### Security

- **Bearer tokens hashed at rest.** Session cookies, password-reset codes, email-verification codes and station-delete codes are now stored hashed with a server-side pepper. A database-only leak no longer yields usable tokens - the attacker also needs the server secret.
- **Breaking on upgrade.** The migration removes the plaintext token columns. Every active session and pending recovery link is invalidated; users sign in again once, and pending password-reset / email-verification / station-delete emails have to be re-requested.
- **New required production secret: `auth.tokenPepper`.** Generated automatically on first boot if not already configured. Demo / dev runs fall back to a fixed placeholder.
- **Markdown is sanitised before display.** wiki articles, station pages and legal documents pass through a strict HTML allow-list. Scripts, inline event handlers, `javascript:` URLs, cross-origin iframes and off-allow-list images are stripped; legal documents additionally forbid images and iframes.
- **Uploaded files served with a safe content type.** User uploads (wiki files, wiki presentations, board ticket attachments, public page files) are only served with their declared content type if it's PNG, JPEG, WebP, GIF or PDF; everything else falls back to `application/octet-stream`. Download filenames are sanitised so a crafted upload name cannot inject extra response headers.
- **Federation signatures bind method, path and recipient.** A captured signature can no longer be replayed against a different endpoint, peer or HTTP method. Senders include a per-request nonce; receivers reject duplicates inside the timestamp window.
- **Breaking on upgrade for federation.** The federation protocol revision bumps automatically; unfixed peers will fail signature verification until both sides are upgraded. Coordinate the upgrade with each partner.
- **Auth endpoints rate-limited.** Login, forgot-password, resend-verification, register, verify-email, set-password, change-password, confirm-email-change and refresh all have leaky-bucket limits per IP and (when the request carries an identity) per email or account. Exhausting a bucket returns `429 Too Many Requests` with a `Retry-After` header.
- **Email enumeration on auth endpoints removed.** Registering with an already-used address always reports success and notifies the existing owner out of band. Login responds with a single generic message for wrong account, wrong password and missing permissions; the password check runs in constant time so timing cannot distinguish the cases.
- **Stronger password policy.** New passwords must be at least 12 characters. The hash algorithm now SHA-256-pre-hashes the plaintext before BCrypt, so passphrases longer than 72 bytes no longer collide on their first 72 bytes. Existing hashes still verify and migrate to the new algorithm on the next successful login.
- **HIBP breach checking.** New passwords are checked against Have I Been Pwned before being accepted, and the password is re-checked in the background after every successful login - a match forces a rotation on the next login. Operators can tune or disable the lookup via the new `auth.hibp` config block. Both paths fail-open on an HIBP outage.
- **Password rotation invalidates other sessions and recovery tokens.** Self-service password change keeps the user's current browser signed in; admin reset and token-based set-password log out every session. Each rotation sends an out-of-band notice to the account email.
- **Two-step email change.** Both the old and the new address must click their respective confirmation link before the change commits. The release mail tells the previous owner that someone tried to move their account away and recommends a password reset.
- **Path-traversal hardening.** Image, public logo and admin legal-document routes reject any path segment that would resolve outside the configured directory. Member UUIDs in path segments must be valid UUIDs.
- **Cross-station avatar disclosure closed.** A member's avatar can no longer be fetched by member UUID alone. The caller must share a station membership, be an instance admin, or have an active federation partnership with the target's station.
- **SSRF protection on federation outbound URLs.** Federation and webhook URLs are rejected when the scheme is not HTTPS or the host resolves to a loopback, link-local, private, multicast or otherwise reserved IP. A new `federation.allowPrivateHosts` flag (default off; on in tests and local-dev) bypasses the check during development.
- **Magic-byte sniff for uploaded images.** Image uploads are validated against the PNG / JPEG / WebP / GIF signatures and refused before being written if they don't match.
- **TRACE logs redact credentials.** Bearer tokens, federation signatures and station identifiers are masked in TRACE-level request and response logs.
- **Stronger ETag.** Conditional responses now use a SHA-256-based ETag instead of a 32-bit string hash, eliminating the risk of a forged "not modified" response.
- **Static-file serving removed from the API backend.** The Java process only serves `/api/v1/...` and `/docs` now; the Nuxt server owns every browser-facing route. Misconfiguring the old static-files directory can no longer publish a sensitive folder to the public internet.
- **Generic 400 responses scrubbed.** Unexpected validation errors return a generic "Invalid input" body to the client while the full details still reach the admin problem feed for operators.

### Changes

- **Admin sidebar reorganised.** Every monitoring entry lives under "Monitoring" (problems, problem reports, storage, API status, feed metrics, traffic, discovery, maps) and the dev-only data-tracking inspector lives under "Dev Tools". Update any bookmarks to the old top-level paths.
- **Waiting-list status page rewritten.** The page now shows the e-mail used for reminders under the name, the date the entry joined the list, the next confirmation deadline, and a queue position derived from the waiting-list score (highest score first, oldest entry as tiebreaker) - labelled as a rough indicator rather than the literal admission order. Guardian rows render their full name with e-mail as a fallback.
- **Member editor.** The join-date control moves from the General tab to the Profile tab, next to first name, last name and e-mail.
- **Waiting-list entry detail page.** Metadata chips align consistently and wrap cleanly on narrow widths.
- **Per-run log file.** The server writes a fresh log file at `logs/ember-<timestamp>.log` on every startup, alongside the existing console output.

## v26.8.0

### New Features

#### Discovery Chain (Cross-instance Catalog)

A new two-layer protocol lets every Ember instance build an organic, asynchronously-refreshed catalog of *other Ember instances* and surface their `PUBLIC`-scoped stations on a single discovery page - including stations the local instance has never federated with. See `.concept/discovery.md` for the full design.

- **Ed25519-signed gossip** - every instance owns a long-lived Ed25519 keypair generated on first boot under `data/discovery/`. The fingerprint `sha256(publicKey)[:16]` is the stable instance id used in logs and the admin UI. Distinct from the per-partner RSA keys used by federation, so discovery and federation key rotations stay independent.
- **Async-first ping/callback** - pinging another instance returns `204` immediately; the actual peer list comes back via a delayed `POST` to the originator's callback URL. No long-lived HTTP connections on either side, and slow peers can't pile up against the requester. Replay-protected per-nonce, drift-checked ±5 min.
- **Public station catalog endpoint** - `GET /public/discovery/stations` returns every `PUBLIC`-scoped station with bucketed member count (`<10 / 10-50 / 50-200 / 200+`) so small stations don't leak exact size. `INSTANCE` and `NONE` scopes are filtered at the SQL level, never trusted to the application layer alone. Cacheable for 5 min.
- **Instance info probe** - unauthenticated `GET /public/discovery/info` returns `{baseUrl, instanceId, publicKey, softwareVersion, discoveryEnabled}`. Drives manual peer addition, admin "test connectivity" checks, and any future external aggregator.
- **Bootstrap via federation** - on boot the instance walks its active federation partners, probes their info endpoint, and seeds the peer registry as `BOOTSTRAP` source. No global seed list - operators stay in control of who they federate with first.
- **Manual admin add** - admins can register a known instance by base URL; the discovery public key is fetched from the peer's info endpoint and may optionally be pinned to an admin-supplied value so URL/key drift is caught at add time.
- **Reputation + back-off** - signature failures (−20), timeouts (−1), invalid announcements (−2), and admin downvotes (−50) accumulate per peer; reputations below −50 trigger a 24h ping back-off. Successful callbacks and station fetches each add +1; a daily decay pulls negative scores toward zero by 5/day so transient outages don't permanently degrade a peer.
- **Hard blocklist** - admin-managed list of base URLs or public keys that are refused on both sides of the protocol regardless of reputation. Outbound pings, inbound pings, callbacks, and station fetches all consult the list.
- **Per-instance admin settings** - `discovery_enabled` (kill switch for outbound pings and the public stations endpoint), `discovery_max_depth` (0..10, default 2 - fan-out hint attached to pings), `discovery_ping_interval_minutes` (default 60, minimum 60).
- **Schedulers** - ping cycle (60 min), station-listing refresh (6 h), nonce GC (5 min), reputation decay (24 h). All initial delays staggered so federation seeding fills the registry before the first ping cycle.
- **Admin UI** under `/admin/discovery` - identity card (showing our own instanceId, publicKey, baseUrl), settings panel, peer registry with per-row actions (upvote / downvote / block / unblock / ping now / delete), manual add with probe, blocklist editor, "Discover now" trigger that pings every usable peer and refreshes the station cache in one shot, and "Seed from federation" trigger that rescans the federation partner list.

### Changes

#### Calendar Multi-day Events

- **Google-calendar-style spanning bars** on `/station/events/upcoming` - multi-day events render as a single continuous bar across the week grid instead of one chip per day. Bars carry the event's category colour, round only on the start/end sides, and pack into lanes so multiple overlapping multi-day events stay readable.
- **Recurring multi-day events** - the same spanning logic now enumerates per occurrence of recurring events (weekly, monthly-first, quarterly, yearly), so a multi-day recurring meeting spans correctly on every occurrence and not just the first.
- **Fix `multiDayEndDate` in the upcoming list view** - recurring events no longer display absurd ranges like `Samstag, 2026-07-04 – Sonntag, 2026-06-14`; recurring entries skip the range entirely and one-time events whose end falls on the start day collapse to a single date.

## v26.7.1

### Changes

#### Personal Feed Overhaul (iCal, Atom, RSS)

Every member's personal calendar and notification feed got a top-to-bottom rewrite so feed readers like Thunderbird, Apple Calendar, NetNewsWire, Feedly, and Reeder surface the same context that the web UI does.

- **Guardian-aware visibility** - the iCal feed only hides events when *every* relevant registration is declined/denied, so a guardian whose child is going still sees the event. Events whose registration deadline has passed without any active registrations drop out to keep the calendar clean.
- **Rich iCal event entries** - every event now carries category, recurrence label, registration deadline/limit/status, custom field values, per-managed-member registration breakdown, station-timezone-aware timestamps, and a tap-to-open web link. Cancelled events get a localised `[Cancelled]` prefix so clients strike through or hide them.
- **New `LOCATION` event field** - feeds the standard iCal `LOCATION` property so phones and calendar apps turn it into a tap-to-navigate map link.
- **Rich notification feed entries** - RSS/Atom entries carry a semantic HTML body (status badges with Unicode markers, prominent action button), a plain-text fallback for readers that strip HTML, the notification's actor as the entry author, both localised and stable filterable categories, and embedded images with meaningful alt text.
- **Event context in notifications** - new-event, reminder, cancellation, and registration-status entries surface the event's start/end timestamps and every non-empty custom field value (location, meeting point, notes, …) so feed readers carry the same info as the event-detail page.
- **Rich entry titles** - feed titles now read `News: Q3 schedule published`, `Procurement requested: Hose 25m`, `Registration ✓ Accepted: Open Training`, etc. instead of a bare category. Long fragments are truncated on a word boundary.
- **Same-day event range merge** - events whose start and end fall on the same day collapse into one `When: 15 Sep 17:00 – 19:00` row.
- **Live context lookups** - feed entries pull fresh details at render time: lost-and-found find/claim dates, lending date ranges, inventory ownership (organisation-owned / member-owned / mixed), board ticket title/assignee/priority, procedure progress, and storage-warning category breakdowns.
- **Embedded lost-and-found images** - feed readers can fetch item images via a token-scoped endpoint without exposing the rest of the API.
- **Atom is the recommended format** - featured prominently on the feed settings page with an explainer. RSS collapses into an "emergency fallback" section. iCal gets its own card explaining the calendar-subscription use case.
- **Verbosity presets** - three radio buttons on feed settings (Rich / Compact / Minimal) rewrite the copied URL accordingly. Persists locally; Rich is the default.
- **Privacy hardening** - the feed token never leaks via `Referer` and leaked URLs can't be picked up by search engines. The Regenerate-token / Revoke-token buttons show a confirmation modal warning that the action breaks every subscribed reader immediately.
- **Accessibility** - semantic HTML, `dir="auto"`, persistent link underlines, 44px tap targets, Unicode status symbols so meaning survives monochrome rendering and colour-blindness.

#### Notifications

- **Aggregated batch event notifications** - bulk-created events produce one batched notification per recipient instead of one per row.
- **Complete EN/DE coverage** - every notification type now has a localised category label and message.
- **Correct singular/plural handling** for `newEventsBatch`, `eventReminder`, `registrationDeadlineExpired`, and the email digest subject.

#### Recurring Events

Reminders for recurring events used to deep-link to a generic event page and comments merged across every occurrence. Both are now occurrence-aware end-to-end.

- **Date-aware deep links** - weekly reminders land on the right occurrence.
- **Detail view bound to a single date** - derived from the URL or the next occurrence. The redundant "Next date" container is gone; the date is shown directly as the `Start` / `End` rows.
- **List ↔ calendar toggle on `/station/events/upcoming`** - new month-grid view; the user's choice persists in `localStorage`.
- **Mobile-tight calendar layout** - reclaims roughly 60 px of horizontal space on a 360 px viewport (~21 % wider cells).
- **Per-occurrence comment threads** - comments on a specific occurrence of a recurring event stay scoped to that occurrence.

#### Feed Telemetry (Admin)

A new admin panel under "Monitoring → Feed-Telemetrie" charts feed usage and performance.

- Four summary cards (total requests, fully rendered, 304 cache hits, average render duration), three ECharts diagrams (requests-by-type, latency histogram, daily volume), a status-code breakdown table, and a global reader leaderboard.
- **No per-token attribution by design** - a station admin with DB access cannot derive which member uses which reader.
- Configurable retention windows; default 3 days for request stats, 90 days for feed metrics.
- Help center article explaining every chart, the histogram colour code, the relevant HTTP status codes, and the privacy posture of the reader leaderboard.

#### News View Tracking

- News entries are silently recorded as "seen" when fully visible for 800 ms (distinct from the explicit "I've read this" acknowledgement).
- News editors see a new eye icon on each entry; clicking opens a modal listing who has seen the entry and who hasn't.

#### Backend-driven Search

- The upcoming-events search bar now hits the backend (debounced 250 ms, case-insensitive) instead of filtering the already-loaded page.
- A new prominent `SearchInput` component (primary-color border, magnifying-glass prefix, clear button) replaces 11 page-level search bars (events, help center, board tickets, procedures, protocols, wiki, lending offers, quiz catalogs, …).

#### Other Improvements

- **Calendar view multi-day events** - one-time events with multi-day duration now render on every day from start to end.
- **Guardian sees own inventory page** when at least one of their managed members owns an item.
- **Exchange type column** gated by `INVENTORY_EXCHANGE`.
- **Notification settings shortcut** from the dashboard notifications panel.
- **Reactive item state** - submitting an exchange request flips the inventory card into its "exchange pending" state immediately.
- **`/station/quiz/tests` accessible to anyone** - the page handles permission gating internally.
- **Event notes** no longer require member-notes permission for event managers.
- **Quiz reviewers** can list catalog names with `TEST_RESULT_READ` alone.
- **`Exchanged` status renamed to `Done`** (German `Erledigt`) for clarity.
- **`RestrictionPicker` AND/OR toggle** is clearer (two side-by-side buttons with both words always visible).
- **Rich text editor active icon** is finally readable (primary color glow instead of black-on-primary).
- **Comment line breaks preserved** when submitting (Chrome/Edge wrap each line in a `<div>`).
- **Help link for `/station/events/new`** now resolves to a dedicated article instead of a broken redirect.
- **Settings intro tour step** navigates to the page it actually describes.
- **Profile absences row** alignment fixed (date stays centered with the name).

#### Bug Fixes

- Lost-and-found, board ticket, and news notifications now deep-link to the correct page (previously fell back to the dashboard).
- Self-edit on comments now works correctly across news, wiki, and events.
- Wiki tag filter actually filters (was a no-op for search results and missing entirely for browse mode).
- Quick-check skipping no longer leaves the process hung with nothing rendered.
- Attendance config pages reappear (a `.gitignore` overmatch had been silently dropping them from VCS, so demo deploys 404'd).
- `PAGE_EDIT` / `PAGE_MANAGER` permissions are now actually grantable.

### Technical

- **Feed plumbing** - Conditional GET (ETag + If-Modified-Since) on every endpoint; per-token leaky-bucket rate limiting (10 burst, 5/min refill); body size caps (RSS/Atom: last 100 notifications, iCal: `[now − 7 days, now + 1 year]`); per-entry failure isolation; `Referrer-Policy` and `X-Robots-Tag` on every response.
- **Atom `<summary>` / `<content>` swap** - ROME maps `setDescription` → `<summary>` and `setContents` → `<content>`; previously reversed. Duplicate-`term` categories disambiguated via `scheme="urn:ember:notification-type"`.
- **New shared utility `dev.chojo.ember.util.LeakyBucket`** and `HelpCenterHint` Vue component.
- **Notification pipeline** - new `EventsBatchCreated` domain event aggregates bulk notifications; `NotificationService.notify*` now enforces a `NotificationLink` (fails fast otherwise).
- **Recurring events** - new `event-detail-date` route (`/station/events/{id}/{date}`); nullable `event_comment.event_date`; `RemoteCommentRequest` federation payload carries `eventDate` (backwards compatible with peers that omit it).
- **Typed date fields** - `LocalDate` instead of `String` on comment / reminder payloads (Jackson ISO `yyyy-MM-dd`).
- **Permission model cleanup** - `api.roles` → `api.auth` package rename (~160 import sites). `RoleValidation` → `PermissionValidation`, `RolesTest` → `PermissionsTest`. Frontend: `RoleSelector.vue` deleted, `RoleStep.vue` → `UserTypeStep.vue`, `RolesHelp.vue` → `PermissionsHelp.vue`; matching i18n key sweep.
- **`MemberIdentity.sameMember(other)` helper** - UID-only equality for ownership checks; adopted in news / event / wiki comment routes and their federation variants. Fixes self-edit when DB-loaded vs. session-enriched identities are compared.
- **`StationIdModule` deserializer added** - previously serializer-only, so round-tripped UUID strings on `int` fields blew up with `InvalidFormatException`. `partnerStationId` added to the field-name set.
- **Bulk-friendly registration lookup** - `EventRepository.findRegistrationsByMembers(Collection<Integer>)` collapses N queries into 1 for guardian iCal feeds.
- **Schema migrations** - patch_11 (`station_event.updated_at`), patch_12 (`feed_metric_daily`, `feed_user_agent_stat`, `event_comment.event_date`, `EXCHANGED` → `DONE` rewrite, `news_view` table, `PAGE_EDIT` / `PAGE_MANAGER` backfill). `data_tracking.json` refreshed and verified.
- **`npm run build` now runs the four convention linters** (`lint-icons`, `lint-conventions`, `lint-helpcenter`, `lint-locales`) before `nuxi build`, matching `build:spa`. Two argument-order bugs in `lint-conventions.mjs` fixed.
- **`helpcenter-admin` layout** split from the generic `helpcenter` layout so the two sidebars are decoupled.
- **Component extractions** to satisfy the 500-line view-size lint: `useKbTagFilter`, `KbDeleteModals`, `KbFiltersBar`, `KbFileContent`.
- **rome-modules dependency** added for MediaRSS support.
- **Demo seeders** refactored to call real services (`NewsService`, `EventService`, `ExchangeService`, …) so notifications fire organically with correct link metadata. New `DemoLostAndFoundSeeder`; one showcase notification of every type seeded for the demo admin.
- **Test infrastructure** - new `UserFeedRoutesIntegrationTest`, `LeakyBucketTest`, `FeedFingerprintTest`, `FeedRateLimiterTest`, `IcalEventRendererTest`, `NotificationFeedRendererTest`, `FeedMetricsRepositoryTest`. `NotificationServiceTest` expanded with pluralisation coverage and a `notifyRejectsDataWithoutLink` regression. `jacocoCoverageCheck` and `testTracking` green.

## v26.7.0

### New Features

#### Storage Monitoring & Quota System
- **Per-station storage tracking** - tracks file storage usage across 5 categories: wiki files, board attachments, page images, avatars, and other images
- **Quota enforcement** - configurable per-category and total storage limits with rejection on exceed (HTTP 413)
- **Quota presets** - reusable named profiles (e.g. Small, Standard, Premium) that can be applied to stations in bulk
- **Per-station overrides** - stations can have custom quotas or use instance defaults from config
- **Warning notifications** - domain event notifies station managers when usage crosses the configurable threshold (default 80%)
- **Automatic reconciliation** - background job recalculates actual usage from DB and filesystem on startup and at configurable intervals
- **Presentation compression** - lossless ZIP recompression of PPTX/ODP files, saving 10-30% for files above the threshold
- **Admin dashboard** - storage overview with summary stats, stacked bar charts per station, category pie chart, sortable station table with status badges and preset assignment
- **Station storage view** - read-only usage view for station managers with bar chart and per-category breakdown
- **Preset management** - CRUD UI with size inputs (number + MiB/GiB/TiB dropdown), apply to multiple stations, delete with confirmation
- **Config** - `storage` section in config.yaml with defaults for all quotas, compression, warning threshold, and reconciliation interval
- **Help center** - help articles for both admin and station storage views

#### Federation Version Broadcasting
- **Startup broadcast** - on boot, pings all remote federation partners to exchange version information
- **Version ping endpoint** - new `/remote/federation/ping` returns the current federation version hash
- **Version backfill** - partners created before version tracking get updated on startup
- **Version at creation** - new partners are created with the current federation version instead of placeholder '0'
- **DTO tracking** - federation version hash now includes inner record DTOs from FederationRemoteRoutes, FederationRoutes, LendingRoutes, and BoardRoutes

#### Public Pages (Layout Editor)
- **Page builder** - stations can create public pages using a lightweight layout editor inspired by WordPress/Elementor
- **Row-based layout** - pages are built from horizontal rows, each containing 1-4 columns with free-form percentage widths
- **Content types** - cells support rich markdown (WYSIWYG TipTap editor), images (upload with fit/sizing), and videos (YouTube embeds or direct URLs)
- **Responsive design** - horizontal rows automatically stack vertically on mobile
- **Page hierarchy** - pages support up to 3 levels of nesting with nested URL paths (e.g., `/page/about/team`)
- **Landing page** - one page can be designated as the station landing page, shown first in the sidebar
- **Station slug** - stations get a human-readable URL slug (auto-generated from name, editable) as alternative to UUID
- **SEO metadata** - per-page meta description and OG image, with auto-generation from content
- **Markdown rendering** - server-side commonmark rendering for public pages
- **Station theming** - public pages display the station's configured theme (colors, feel)
- **Image management** - per-page image upload (max 5 MB), orphaned images auto-cleaned on save
- **Copy/cut/paste** - clipboard for rows and cells with paste buttons between rows
- **Column controls** - visual column split buttons, swap button between columns, free-form resize handles
- **Move up/down** - row reordering via buttons
- **Preview mode** - toggle between edit and preview in the editor
- **Page duplication** - duplicate pages with full row/cell tree
- **Publish/unpublish** - PAGE_MANAGER permission for publishing, unpublished parents hide children
- **Help center** - article explaining page management
- **Demo data** - 4 sample pages (Willkommen, Über uns, Unser Team, Ausrüstung, Mitmachen) with hierarchy

#### Station Public URL
- **Public slug** - stations have a customizable URL slug (e.g., `/public/station/jugendfeuerwehr-musterstadt`)
- **Auto-generated** - slugs created from station name on creation, with dedup
- **UUID redirect** - UUID-based URLs automatically redirect to the slug version
- **Discovery links** - station discovery uses slugs for cleaner URLs
- **Settings UI** - editable slug in federation settings with duplicate detection

#### Public Waitlist Registration
- **Public waitlists** - per-waitlist `isPublic` toggle allows external registration without login
- **Per-field visibility** - each waitlist field can be marked as public or hidden from the registration form
- **Email verification** - registrants receive a verification email; token expires after 24 hours
- **Pending approval** - verified registrations get `PENDING` status, requiring WAITLIST_EDIT approval
- **Approve/reject** - expandable pending entries in the waitlist detail view with approve/reject actions showing full registration details
- **Notifications** - WAITLIST_EDIT users are notified when a new public registration arrives
- **Station toggle** - `publicWaitlistEnabled` station setting controls whether public waitlists are available
- **Public registration page** - list selection, form with public fields, guardian inputs, and email verification flow
- **Verification page** - standalone page at `/public/waitlist/verify/{token}` confirming email
- **Public sidebar** - waitlist link in the public station sidebar when enabled
- **Guardian name split** - guardians now have separate firstname + lastname fields for direct account conversion

#### Public Blog
- **Blog entries** - news articles can be flagged as blog posts via a toggle in the editor
- **Blog badge** - blog entries show a "Blog" badge in the internal news list
- **Public blog page** - blog list with title, excerpt, author, and date; detail view with full HTML content
- **Landing fallback** - blog becomes the default landing page when no custom page is set
- **Station toggle** - `publicBlogEnabled` setting controls whether the blog is available
- **Public sidebar** - blog link appears after landing page, before calendar

#### Station Settings UX
- **Reactive save** - federation settings now auto-save on change (debounced 600ms) instead of requiring a save button
- **Save indicator** - shows "Speichern…" spinner and "Gespeichert" checkmark

#### Wiki: Presentation Support
- **Presentation uploads** - upload PowerPoint (.pptx, .ppt) and OpenDocument (.odp) presentations to the wiki
- **Automatic PDF conversion** - presentations are converted to PDF server-side via LibreOffice headless for in-browser viewing
- **Async conversion** - upload returns immediately, conversion runs in the background with status tracking (pending/success/failed)
- **Presentation mode** - full-screen slide-by-slide viewer for PDFs and presentations using pdf.js, with keyboard/click/swipe navigation and slide counter
- **Auto-hiding controls** - presentation mode header and navigation buttons fade out after inactivity for a clean viewing experience
- **Original file download** - download the original presentation file from the file detail view
- **Re-upload** - replace the original presentation and trigger reconversion

#### Procedures (Abläufe)
- **New module: Procedures** - per-user checklists for structured processes (onboarding, equipment handout, etc.)
- **Templates** - reusable procedure blueprints with items and dependency chains, managed by PROCEDURE_MANAGER
- **Procedure instances** - created ad-hoc or from templates, with editable items before submission
- **Assignees** - assign procedures to one or more members with member picker
- **Item dependencies** - items can depend on other items (DAG), blocked items shown with lock icon
- **Public/private visibility** - procedures and individual items can be marked private (only visible to PROCEDURE_EDIT users)
- **User-assigned items** - items can be flagged as checkable by assignees; other items require PROCEDURE_EDIT permission
- **Resolve/reopen** - procedures can be resolved at any time and reopened if needed
- **Notifications** - domain events for assignment, resolution, reopening, and item completion
- **Sidebar integration** - badge shows open procedures; visible to all users with assigned procedures
- **Demo data** - 2 templates (onboarding, equipment handout) and 4 sample procedures with mixed states
- **Help center** - overview article for the procedures module

#### Server-Side Rendering
- **Nuxt 3 SSR migration** - frontend migrated from Vue SPA to Nuxt 3 with hybrid rendering: SSR for public pages, ISR for help center, SPA for authenticated station/admin views
- **Two-container deployment** - separate backend (Java) and frontend (Nuxt) Docker images for independent scaling and deployment

#### SEO
- **Dynamic sitemap** - `@nuxtjs/sitemap` generates `/sitemap.xml` with static pages and dynamic station URLs fetched from the discovery API
- **robots.txt** - crawl rules allowing public pages (`/discovery`, `/public/`, `/helpcenter/`) and blocking private routes (`/station/`, `/admin/`, `/api/`)
- **Canonical URLs** - `useCanonical` composable adds `<link rel="canonical">` and `og:url` to all public pages
- **Open Graph & Twitter cards** - all public pages include OG tags (title, description, type, image, locale, site_name) and Twitter card meta
- **Structured data (JSON-LD)** - `SoftwareApplication` on homepage, `Organization` on station pages, `Event` on public calendar (enables rich results), `BreadcrumbList` on wiki navigation
- **SearchAction schema** - sitelinks search box on discovery page
- **Google optimizations** - `max-image-preview:large`, `max-snippet:-1`, `max-video-preview:-1` for richer search result previews
- **Google Search Console** - optional `NUXT_PUBLIC_GOOGLE_SITE_VERIFICATION` env var for site verification
- **Help center SEO** - `HelpArticle` component auto-generates meta description and OG tags from article title/subtitle for all 142 help pages

#### Data Tracking System
- **`data_tracking.json`** - single source of truth for every DB table tracked in station transfer, GDPR export, and GDPR deletion. Stores per-column verification flags, FK metadata, lookups, output shape, custom scope paths, and PG `COMMENT ON TABLE`/`COMMENT ON COLUMN` text (descriptions excluded from the hash so editing comments doesn't invalidate verification)
- **Metadata-driven station export/import** - `GenericTableExporter` and `GenericTableImporter` generate SELECT/INSERT queries dynamically from the tracking metadata. `StationExportService` and `StationImportService` are now thin orchestrators with no per-table SQL
- **Topological table order** - `TableOrder` derives the export/import order from FK dependencies (skipping `SET NULL` FKs to break cycles); no hand-coded `TABLE_ORDER` list
- **Custom scope support** - tables reached via an incoming FK (e.g. `account` through `station_member.account_id`) declare a `customScope` in tracking and the engine emits an `IN (SELECT … FROM viaTable WHERE …)` filter
- **FK-flattened lookups** - `lookups` array on `TableEntry` adds joined fields like `account_email` to exported rows; the importer resolves them back to local FK ids
- **Output shape per table** - `SINGLE` for one-row-per-station tables (`station`), `FLAT` for enum-only tables (`station_disabled_module`); the wire format is keyed by DB table name
- **Account migration** - accounts/credentials transfer via `customScope` through `station_member`; existing target accounts (matched by email) are linked as-is, new accounts are created with `force_password_change=TRUE`
- **Federation state transfer** - every federation table (`federation_partner`, capability, share configs across boards/inventory/wiki/protocol/quiz, event/news federation) now transfers with the station; the private key column transfers too so partners keep recognising the station post-migration
- **Metadata-driven GDPR export** - `GenericGdprExporter` builds queries from `gdprExport.identityColumns` matching the requested identity type (`ACCOUNT_ID`/`MEMBER_ID`/`MEMBER_UID`). `GdprExportService` shrank from ~470 hand-coded lines to a thin orchestrator; output keyed by DB table name (`accountTables`, `memberTables`, `memberUidTables`)
- **Metadata-driven GDPR deletion** - `GenericGdprDeleter` honours each `gdprDeletion` strategy (`DELETE_EXPLICIT`, `NULL`, `ANONYMIZE` with type-derived sentinels - zero-UUID, `"Gelöscht"`, NULL for nullable int - and `CASCADE`/`RETAIN`/`RETAIN_UNLINKED`/`NOT_APPLICABLE` no-ops with audit logs). UPDATEs run before DELETEs across all tables; DELETEs in reverse-topological order
- **Dev-mode admin panel** - `/admin/data-tracking` view available only when `Demo.dev()` is true (frontend tree-shakes via `import.meta.env.DEV`). Color-coded status badges, summary dashboard, search by table name / column name / description, batch status changes, per-column verified toggles, multi-select dropdowns for `ignoredColumns`, fully editable GDPR deletion strategies, foreign-key chips with key icons, dangling-reference audit banner that flags MEMBER_ID identity columns without an FK to `station_member`, CASCADE chip warnings when the FK parent's effective strategy isn't actually a deletion
- **Federated uploader for board attachments** - `board_ticket_attachment.uploaded_by INT REFERENCES station_member` replaced with `uploader_station_uid UUID` + `uploader_member_uid UUID`; matches the federated identity pattern already used on `board_ticket.creator_*`, `board_ticket_comment.author_*`, `board_ticket_transition.actor_*`, `board_ticket_watcher.watcher_*`. Federated members from partner stations can now attach files

#### Documentation
- **Environment variable reference** - hosting help page now documents all env vars organized by category: Database, API, Mailing, Auth, Theming, Tools, Frontend, Demo, and Docker/Compose - each with default value and beginner-friendly description

### Improvements
- **Type-safe API responses** - replaced ~50 `Map.of()` API responses across routes, services, and export classes with typed Java records for compile-time safety
- **CI retry** - test jobs (repository, service, other) retry once on failure; Docker push steps retry up to 3 times for transient registry errors
- **CI coverage job** - no longer re-runs all tests; skips the default `test` task since coverage data is downloaded from artifacts
- **FileInput component** - new reusable styled file picker component replacing raw `<input type="file">` elements across the wiki
- **Frontend Docker image** - replaced `nixos/nix:latest` with `node:24-alpine` for dramatically faster builds (no nix-shell overhead)
- **Inventory item status** - item detail now shows "Zugewiesen" (assigned) or "Verfügbar" (available) instead of generic "Aktiv"
- **Inventory member avatars** - member names in inventory edit view now display with avatars via MemberName component
- **Members sidebar badge** - now includes both pending changes and waiting list entry counts
- **Inventory sidebar badge** - shows pending exchange request count on the inventory section

### Bug Fixes
- **Help center waiting list link** - home page feature tile linked to non-existent route `/helpcenter/station/members/waitinglist` instead of `/helpcenter/station/members/waiting-lists`
- **Inventory item assigned user** - assigned user was not shown on the item detail page; lookup relied on history entries instead of the direct assignment
- **Permission picker rollback** - unchecking a parent permission (e.g. LOST_AND_FOUND_MANAGE) discarded previously selected child permissions (e.g. LOST_AND_FOUND_CREATE) instead of restoring them
- **My Inventory tab visibility** - sidebar tab was always visible even when the user had no assigned inventory items
- **Orphaned quiz attempt rows** - `quiz_test_attempt.member_id` and `graded_by` were bare INT columns without FKs, so deleting a member left dangling references. Both now FK to `station_member.id` with `CASCADE` and `SET NULL` respectively

### Technical Changes

#### Data Tracking Backend
- **`DataTracking` records** - `TableEntry`, `ColumnEntry`, `ForeignKey`, `Lookup`, `CustomScope`, `TransferContext`, `GdprExportContext`, `GdprDeletionContext`, `DeletionStrategy`, `IdentityColumn` with `Status`/`Strategy`/`IdentityType`/`OutputShape`/`Scope` enums
- **`SchemaReader`** - reads PG `information_schema` plus `obj_description` / `col_description` for table+column comments; emits `RawTable` / `RawColumn` / `RawForeignKey`
- **`HashComputer`** - deterministic SHA-256 over columns + FKs; descriptions intentionally excluded
- **`DataTrackingRefresher`** - merges live schema into `data_tracking.json`, refreshing descriptions on every run and preserving verification flags
- **`StationScopeResolver`** - BFS over the FK graph to find the join chain from any table to a `station_id` column; handles the `station` table itself via `id`, skips `SET NULL` FKs
- **`TableOrder.topological`** - Kahn's algorithm over `dependsOn`, breaks cycles via `SET NULL` skipping, leftover nodes appended alphabetically for stable output
- **`GenericTableExporter`** + **`GenericTableImporter`** + **`GenericGdprExporter`** + **`GenericGdprDeleter`** - engine classes driving the four major flows
- **`DataTrackingAdminService`** - dev-mode only service backing the admin panel, file-path-configurable for tests
- **`DataTrackingRoutes`** - handlers registered only when `Demo.dev()` is true
- **Engine wiring** - `StationExportService`/`StationImportService` dropped ~2400 lines of hand-coded SQL; `GdprExportService` dropped ~470 lines; `GdprDeletionService` dropped ~100 lines. Public API preserved on each
- **DB migration** - `board_ticket_attachment` `uploaded_by` → `uploader_station_uid` + `uploader_member_uid` UUID pair with data backfill; missing FKs on `quiz_test_attempt.member_id` (CASCADE) and `graded_by` (SET NULL) added with defensive orphan cleanup
- **Metadata drift fixes** - `entity_note`, `entity_note_version`, `inventory_item`, `profile_field_change_acknowledgement` identity-column names corrected to match real schema; stale entries removed on `form_answer`, `waiting_list_entry_guardian`, `waiting_list_entry_value`, `waiting_list_invite`, `kb_file`
- **CLI cleanup** - removed `DataTrackingReviewer`/`Prompter`/`ReviewCli`/`BackfillCli`/`TransferMetadataBackfillCli` and their gradle tasks; the dev admin panel covers their use cases. Kept `refreshDataTracking` since the frontend can't read live PG schema

#### Storage Monitoring Backend
- **`StorageCategory` enum** - `wiki_FILES`, `BOARD_ATTACHMENTS`, `PAGE_IMAGES`, `AVATARS`, `IMAGES`
- **`StorageUsageRepository`** - delta updates, absolute sets, per-station/category queries
- **`StorageQuotaPresetRepository`** - preset CRUD, apply-to-station, reset quotas, station preset name lookup
- **`StorageQuotaService`** - quota checking, per-file/image size limits, delta tracking, warning threshold detection
- **`StorageReconciliationService`** - filesystem walk + DB recalculation, runs on startup (1min delay) and at configured interval
- **`PresentationCompressor`** - lossless ZIP recompression with `Deflater.BEST_COMPRESSION`
- **`StorageRoutes`** - station usage, admin overview, preset CRUD, apply/reset, reconciliation triggers
- **`StorageWarningEvent`** + handler - domain event notifying STATION_MANAGER role
- **`SizeParser` utility** - parses "5G", "50M" etc. into bytes and formats back
- **`Storage` config** - Ocular config element with env var overrides (`STORAGE_*`)
- **DB migration** - `station_storage_usage`, `storage_quota_preset` tables; station quota columns + `storage_preset_id` FK

#### Federation Version
- **`FederationVersionBroadcaster`** - eager singleton, pings all remote partners 2min after startup
- **`/remote/federation/ping`** - returns `VersionPingResponse` (typed record, not Map)
- **`FederationVersionComputer`** - now tracks DTOs from `FederationRemoteRoutes`, `FederationRoutes`, `LendingRoutes`, `BoardRoutes`
- **`FederationRepository.backfillPartnerVersions`** - updates all partners with version '0' on startup
- **`FederationRepository.createPartner`** - sets `federation_version` to current version at creation time

#### Sitemap
- **Jackson XML serialization** - replaced manual XML string concatenation with typed records and Jackson `XmlMapper`
- **`lastmod` dates** - wiki files and pages include W3C Datetime `lastmod` from `updatedAt`; index URLs derive `lastmod` from their most recent child
- **Caffeine caching** - sitemap responses cached in-memory for 6 hours

#### Station Applications
- **Enum status** - `StationApplication.status` changed from raw string to `ApplicationStatus` enum
- **DB migration** - existing lowercase status values normalized to uppercase

#### Public Waitlist Backend
- **PENDING status** - new `WaitingListEntryStatus.PENDING` for entries awaiting approval
- **Verification tokens** - `waitlist_verification_token` table with 24h expiry
- **Domain event** - `WaitlistPublicRegistration` event + handler for WAITLIST_EDIT notifications
- **Email template** - verification email in DE/EN

#### Guardian Schema
- **Name split** - `waiting_list_entry_guardian.name` replaced with `firstname` + `lastname` for direct account creation
- **`GuardianInput` type** - extracted from inline object types in frontend for type safety

#### Badge Convention
- **Lint rule** - error-level rule flags `<span>` with `rounded-full` + padding; must use Badge components
- **Refactored** - 54 violations converted to PrimaryBadge, SecondaryBadge, SuccessBadge, etc.
- **Inline type rule** - warning-level rule flags `ref<{ ... }>` patterns that should use named types

#### Bug Fixes
- **AccountRepository.setEmailVerified** - missing `= TRUE` in SET clause
- **EventCommentRepository.delete** - missing `= TRUE` in soft-delete SET clause
- **WaitingListFieldConfig deserialization** - `FieldRequest.config` changed to `String` to match frontend JSON contract

#### Federation Routes
- **Route restructure** - federation management moved from `/station/manage/federation` to `/station/federate` to fix sidebar prefix overlap

#### Help Center
- **Roles page** - rewritten to use correct "Benutzertypen & Berechtigungen" terminology
- **Federation page** - added missing i18n keys (shared5-7, dummy content keys)
- **FormLabel component** - extracted repeated label pattern into reusable component
- **Page editor help** - dedicated help center page for page editor route

#### Demo Service Refactoring
- **DemoService split** - reduced from 2180 to 679 lines by extracting 4 new seeders:
  - `DemoMemberSeeder` (643 lines) - groups, profile fields, users, tags
  - `DemoEventSeeder` (684 lines) - categories, events, attendance, templates
  - `DemoNewsSeeder` (214 lines) - news articles with comments
  - `DemoPageSeeder` (174 lines) - public pages with hierarchy
- **Parallel seeding** - member seeding runs first, all other seeders run in parallel

#### Frontend Architecture
- **`useCanonical` composable** - reusable canonical URL + `og:url` injection from `NUXT_PUBLIC_SITE_URL`
- **`__sitemap` server route** - Nitro server route fetching discoverable stations for dynamic sitemap entries
- **`build.mjs` wrapper** - polls for build output completion, then SIGKILL's the detached nuxi process group to work around esbuild hang

#### CI/CD
- **`ignore-checks`** - Docker Build workflow excludes `Verify Docker Build` from `wait-on-check-action` to prevent deadlock

## v26.6.1

### New Features

#### Mention System
- **Bulk mentions** - mention entire groups, all event participants, registered members, or declined members in comments
- **Mention UI with avatars** - mention dropdown shows user avatars, name colors, and display tags
- **Guardian notifications** - event-related bulk mentions also notify guardians of mentioned members
- **Restricted mention lists** - when content is restricted to certain groups, only eligible members appear in the mention picker

#### Notifications
- **Mention notifications** - dedicated notification for mentions, separate from comment reply notifications
- **News mention notifications** - mentioning users in news comments now triggers notifications
- **News author in notifications** - new news notifications now show the author name

#### Event Detail
- **Tab layout** - event detail page split into Info and Registrations tabs
- **Non-manager registration display** - pending registrations show as simple cards for users without confirmation permissions

### Bug Fixes
- **Event registration date** - registration and decline actions now use the correct event date instead of defaulting to today
- **Recurring event next occurrence** - correctly shows today as next occurrence when the event hasn't ended yet
- **Notification links** - comment and mention notifications for events now link to the specific event detail page instead of the events list
- **Requirements redirect** - requirements page redirects to the dashboard when there are no pending requirements instead of showing an empty page
- **Avatar loading** - user avatars no longer re-fetch on every hover in the mention dropdown

### Improvements
- **Mobile-friendly tile reel** - home page tiles are responsive (1 on mobile, 2 on tablet, 3 on desktop) with always-visible navigation arrows and touch swipe support
- **Sidebar home link** - clicking the Ember logo/name in the sidebar navigates to the home page

### Technical Changes

#### Database
- **Generated `full_name` column** - `account.full_name` stored generated column replaces repeated `TRIM(first_name || ' ' || last_name)` in SQL queries (patch_7)

#### Backend Architecture
- **`MentionType` enum** - replaces raw strings for bulk mention types (`GROUP`, `EVENT`, `REGISTERED`, `DECLINED`)
- **`BulkMentionedInComment` domain event** - new event type resolved by `BulkMentionedInCommentHandler` to individual member notifications
- **`COMMENT_MENTION` notification type** - separate from `NEWS_COMMENT`, with `CommentMention` params and own locale key
- **Wiki comment events moved to service** - domain event publishing for wiki comments moved from `KnowledgeBaseRoutes` to `KnowledgeBaseService`
- **`NewsService` resolves author name** - derives author name from `MemberIdentity` via account lookup instead of requiring callers to pass it
- **Event date validation** - backend derives event date for one-time events from `startTime` and validates day-of-week for recurring events
- **Restriction-filtered completions** - `/station-members/completions` accepts optional `restrictionType` and `entityId` params to filter by entity visibility

#### Frontend Architecture
- **`EventRegistrationsTab` component** - extracted registration logic from `EventDetailView` (319 lines, down from 506)
- **`MentionInput` unified suggestions** - refactored to support members, groups, and special mentions in a single dropdown
- **`UserAvatar` watcher fix** - watches derived `stationUid/memberUid` string instead of deep-watching the identity object

## v26.6.0

### New Features

#### Boards (Planer)
- **Kanban boards** - per-station scrum/kanban boards with customizable lanes, drag-and-drop ticket reordering between lanes, and position indicators
- **Ticket management** - create, edit, delete tickets with title, rich markdown description (tiptap editor), priority (5 levels with icons), assignee, due date, and custom fields
- **Checklists** - add checklists to tickets with drag-and-drop reordering, progress bar, and bulk delete
- **Ticket links** - link tickets with typed relationships (Relates to, Blocks, Blocked by, Causes, Caused by) with confluence-style display
- **Weblinks** - add external URLs to tickets
- **File attachments** - upload files to tickets with tile-based preview grid; image thumbnails, PDF viewer, and CSV table preview in a fullscreen overlay with keyboard navigation (arrow keys)
- **Labels** - color-coded labels per board with multi-select dropdown, inline creation, and label filter on the board and archived views
- **Wiki links** - link wiki pages to tickets with title search and folder path display
- **Comments** - threaded comments using CommentThread component with @mentions, reply, edit, delete
- **Watch/unwatch** - subscribe to ticket changes and receive notifications
- **Activity feed** - interleaved timeline of comments, lane transitions, and history entries (priority changes, label assignments, title/description/due date changes, field changes) with rich formatting (lane color pills, priority icons, label badges)
- **Lane colors** - assign colors to lanes; used for lane column top borders and the ticket status button
- **Lane assignee** - custom field type `lane_assignee` that auto-assigns a member when a ticket moves to the referenced lane
- **Backlog** - board-level toggle that creates a hidden backlog lane; dedicated table view at `/station/boards/:boardId/backlog`
- **Archived view** - dedicated table view for tickets past the hide-done-after-days threshold at `/station/boards/:boardId/archived` with label filtering
- **Board overview** - `/station/boards` shows only boards accessible to the user
- **Board management** - `/station/boards/manage` for managers to create, edit, delete boards with settings icon per card
- **Board settings** - lane editor with color picker, field editor (string, number, boolean, enum, date, lane_assignee), backlog toggle, view/edit access restrictions
- **Due date reminders** - daily notification to assignee for overdue tickets not in the last lane
- **Full-text search** - PostgreSQL tsvector/tsquery on ticket title and description with relevance ranking
- **Read-only access** - users with view-only access see all content but cannot edit; all edit controls hidden
- **Drag-and-drop** - tickets between lanes with visual drop indicator; checklist items with grip handles

#### Board Access & Permissions
- **Role hierarchy in board access** - MANAGER role now correctly grants access to TEAM-restricted boards via transitive role expansion
- **Dedicated can-edit endpoint** - `GET /boards/{id}/can-edit` for frontend to check edit permission
- **View/edit access restrictions** - per-board role, group, and tag based access control

#### Permission System
- **Granular permissions** - replaced the flat role system with a hierarchical permission tree; each feature area (events, members, inventory, boards, etc.) has its own read/edit/manage permissions
- **User type permissions** - assign extra permissions to entire user types (Trial, Member, Guardian, Team) station-wide via a new management page
- **Permission picker** - new hierarchical permission selector with collapsible groups, icons, and descriptions; replaces the old flat role checkboxes in member edit and group management
- **Sidebar permission gating** - sidebar links are now shown or hidden based on the user's actual permissions rather than all-or-nothing manager checks
- **Read-only views** - users with read permission but not edit permission see content without edit controls (e.g. waiting list, boards)
- **Granular test permissions** - decomissioned QUIZ_MANAGER; replaced with TEST_CATALOG_VIEW, TEST_CATALOG_EDIT, TEST_CONFIGURE, TEST_RESULT_READ, TEST_REVIEW, and standalone TEST_MANAGER/PROTOCOL_MANAGER under STATION_ADMINISTRATOR
- **Protocol permissions** - PROTOCOL_CONFIGURE for definitions, PROTOCOL_CREATE for runs, PROTOCOL_TESTER for grading
- **NEWS_CREATE renamed to NEWS_EDIT** - covers creating, editing, and deleting news posts; NEWS_FEDERATE gates federation sharing
- **Form permissions** - POLL_VIEW_RESULTS for viewing analytics, POLL_CREATE for creating/editing forms; member restrictions in restriction picker
- **Station management permissions** - granular route permissions (STATION_GENERAL, STATION_LOOK_AND_FEEL, STATION_MAIL, STATION_MODULES, STATION_IMPORT_EXPORT) replace STATION_ADMINISTRATOR; sidebar restructured with manage and federation as separate top-level groups
- **Member permissions** - MEMBER_EDIT replaces MEMBER_MANAGER on import/delete/permissions/user-type routes; MEMBER_MANAGE_TAGS for tag CRUD; MEMBER_READ for GET endpoints
- **Inventory permissions** - INVENTORY_EDIT for update/delete items; MEMBER_READ for member inventory items

#### Member Identity & Display
- **Group colors** - assign a display color to groups; the highest-priority group's color is used as the member's name color everywhere
- **Tag badges** - tags can be marked visible with a color and position; they appear as inline colored pill badges next to member names
- **Unified member identity** - a single identity model (station UUID + member UUID + display name) is used everywhere from database through API to frontend
- **MemberName driven by identity** - the `MemberName` component derives its display name solely from the identity object

#### Waitlist Guardians
- **Multiple guardians per waitlist entry** - each entry can have multiple guardians with name, email, and phone number, replacing the single parent name/email fields
- **Guardian auto-onboarding** - when a waitlist entry is accepted, guardian accounts are automatically created with GUARDIAN user type, LOGIN and MEMBER_GUARDIAN permissions, and linked to the child member
- **Trial member type** - waitlist entries are created as TRIAL type until accepted, then converted to MEMBER
- **Expandable guardian details** - clicking a waitlist entry expands to show guardian contact details
- **Dedicated entry creation view** - adding waitlist entries uses a full page view instead of a modal
- **Waitlist permission split** - new WAITLIST_ADD permission for adding entries without full edit access

#### Member Detail & Edit
- **Member detail tabs** - split into tabs: Profile, Permissions, Guardians, Absences, Inventory, Notes
- **Relations tab** - new tab on member edit for assigning guardians to members and members to guardians
- **Absences tab** - users with MEMBER_EDIT can create, view, and delete absences from the member detail view
- **Permissions tab** - shows user type, permissions with human-friendly names, groups, and tags

#### Event Reminders
- **Configurable reminders** - events and event templates support multiple reminders defined in days before the event
- **Reminder scheduler** - background checker sends EVENT_REMINDER notifications to eligible members
- **Smart targeting** - public events notify all non-declined members; registration-required events notify only accepted/pending registrants
- **Template carry-over** - reminders from templates are applied when creating events from templates

#### Federated Comments
- **Event comments** - comment on events shared by federation partners; comments show the author's station badge
- **News comments** - comment on news posts shared by partners with full threading support
- **Wiki comments** - threaded comments on wiki files with federation support and soft-delete

#### News Federation
- **Per-post sharing** - choose which news posts to share with partners: all partners or specific ones
- **Visibility role** - set a minimum role for shared news visibility at partner stations
- **Federated news in feed** - partner news posts appear inline in the news list, marked with a federation badge

#### Event Cancellation
- **Manual cancellation** - managers can cancel events with a reason
- **Auto-cancellation** - events that don't reach the minimum registration count by a threshold date are automatically cancelled
- **Cancellation notifications** - all registered members receive an EVENT_CANCELLED notification

#### Quiz & Test Improvements
- **New question types** - enumeration, ordering, matching, and fill-in-the-gap questions
- **Readonly catalog view** - users with TEST_CATALOG_VIEW see catalogs and questions with answers without edit controls
- **Test results tab** - test detail view has a Results tab showing all attempts
- **Enriched attempt detail** - single API call returns attempt, full question details, and member identity
- **Grading UX** - "Geprüft & Weiter" / "Geprüft & Beenden" shortcuts; compact icon buttons; reorganized mobile navigation

#### Other
- **Station requirements view** - shows outstanding requirements for the current member with sidebar badge
- **Board improvements** - human-readable URLs, federated ticket links, chronological activity tab, keyboard navigation
- **Sidebar counts** - all sidebar badges load in a single API call
- **Dev error handler** - filename format `HH-mm-ss - source - hash.txt`; `reportCaughtError()` for frontend catch blocks
- **Start/end date sync** - setting a start date auto-fills the end date if empty
- **Modules toggle** - added TEST_PROTOCOL and BOARDS to the modules management page

### Improvements

- **Borderless input fields** - new `borderless` prop on BaseInput/TextInput for clean inline editing
- **Click-to-edit title** - ticket title renders as heading, switches to borderless input on click
- **MemberSelectInput auto-open** - opens dropdown and focuses search immediately on mount
- **IconSelectInput auto-open** - priority selector opens dropdown immediately
- **Click-outside handling** - all sidebar editors (lane, priority, assignee, due date) close when clicking outside the right column
- **Color input component** - new ColorInput.vue for lane color selection in settings
- **SelectInput min-w-0** - global fix for dropdown width issues in flex containers
- **Checklist progress bar** - fixed invisible bar (was using undefined `--accent`, now uses `bg-primary`)
- **Overdue due dates** - highlighted in red on ticket tiles
- **Attachment count on tiles** - paperclip icon with count in ticket tile bottom row
- **Description save button** - replaced checkmark icon with proper "Speichern" PrimaryButton
- **Comment submit button** - changed to "Absenden" matching news comment pattern
- **Sidebar boards** - only shows boards the user can view (managers see all in manage view)

### Bug Fixes

- Fixed getViewAccess/getEditAccess returning empty lists instead of actual stored restriction IDs
- Fixed manage view not showing create/edit controls
- Fixed board managers seeing all boards in sidebar instead of only accessible ones
- Fixed role hierarchy not applied in board access checks (MANAGER not matching TEAM restrictions)
- Fixed file download throwing unauthorized (switched from direct URL to authenticated blob download)
- Fixed `createTicket` CTE missing `attachment_count` column causing runtime error
- Fixed wiki link `folderPath` showing double `/` for root-level files
- Fixed wiki links not loading on initial ticket detail page load
- Fixed checklist progress bar invisible (undefined CSS variable)
- Fixed lane top border using undefined `--accent` variable

---

### Technical Changes

#### Database
- **Patch 6** - 15 new tables: `board`, `board_lane` (with color), `board_field`, `board_view_access`, `board_edit_access`, `board_ticket` (with full-text search vector), `board_ticket_field_value`, `board_ticket_link`, `board_ticket_checklist_item`, `board_ticket_transition`, `board_ticket_comment`, `board_ticket_watcher`, `board_ticket_weblink`, `board_ticket_attachment`, `board_ticket_history`, `board_label`, `board_ticket_label`, `board_ticket_kb_link`
- Generated tsvector column with GIN index for full-text search
- Board-level `backlog_lane_id` FK for backlog support

#### Backend Architecture
- **18 new entity records** with RowMapping: Board, BoardLane, BoardField, BoardFieldConfig, BoardTicket, BoardTicketLink, LinkType, BoardTicketTransition, BoardChecklistItem, BoardComment, BoardWeblink, BoardTicketAttachment, BoardTicketFieldValue, BoardTicketWatcher, BoardTicketHistory, BoardLabel, BoardTicketKbLink, TicketPriority
- **BoardRepository** - CRUD for boards, lanes, fields, labels, access restrictions, backlog management
- **BoardTicketRepository** - CRUD for tickets, links, checklist, comments, weblinks, attachments, field values, watchers, history, wiki links, activity feed (UNION ALL query)
- **BoardService** - access control with role hierarchy expansion via `Roles.expand()`, label management, backlog toggle
- **BoardTicketService** - ticket lifecycle, lane_assignee auto-assignment on move, @mention parsing in comments, watcher notifications, history logging for all changes
- **BoardRoutes / BoardTicketRoutes** - 50+ REST endpoints
- **DueDateReminderChecker** - scheduled executor for daily due date notifications
- **BoardTicketChanged** domain event - consolidated watcher notification for all ticket changes
- **MentionedInComment** extended - `BOARD_TICKET` ethentity type with ticket-detail link
- **LaneData, AccessData, TicketLabelMapping** - extracted to top-level records by spotless

#### Frontend Architecture
- **15 new views**: BoardOverviewView, BoardListView, BoardView, TicketDetailView, BoardSettingsView, BacklogView, ArchivedView + 5 help center pages
- **7 new components**: TicketTile, TicketChecklist, TicketActivity, TicketLinksSection, LabelSelectInput, ColorInput, DragList (reused)
- **boards.ts API** - 40+ functions for all board, ticket, label, attachment, wiki link, and history operations
- **Authenticated file handling** - blob download/preview via axios instead of direct URLs

#### Permission Architecture
- Four new enums: `StationPermission`, `StationUserType`, `InstancePermission`, `InstanceUserType` replacing flat role strings
- `station_user_type_permission` DB table with CRUD API endpoints
- `PermissionPicker.vue` component with hierarchical display, implicit grant hiding, and "granted by" attribution
- Permission granularity across all route handlers; read-only routes accept `_READ` where previously they required manager grants

#### Member Identity
- `uid UUID` column added to `station_member`; `MemberIdentity(stationUid, memberUid)` record replaces dual local/federated representation
- `MemberIdentityFactory` service with `MemberNameResolver` Caffeine caching
- Mention format migrated to `@[stationUid/memberUid:Name]` with legacy support

#### Waitlist & Guardians
- `waiting_list_entry_guardian` table with cascade delete; migration backfills from legacy `parent_name`/`email`
- `event_reminder`, `event_template_reminder`, `event_reminder_sent` tables for reminder tracking
- `EventReminderChecker` scheduled executor (every 30 minutes)
- `QuizCatalogRepository.findQuestionsByIds()` batch query for enriched attempt detail

#### Test Coverage
- **Board repository tests** - 20+ tests covering tickets, lanes, labels, attachments, field values, weblinks, search, history, backlog, wiki links
- **Board service tests** - 25+ tests covering CRUD, access control with role hierarchy, labels, backlog, field values, attachments, comments, watchers, move/reorder/link operations
- **JaCoCo exclusion** - DueDateReminderChecker, EventReminderChecker excluded (daemon pattern)
- All coverage thresholds met: 95% repositories, 90% services, 80% handlers

---

## v26.5.0

### New Features

#### Comments & @Mentions
- **Event comments** - threaded comments on events, just like news comments
- **@Mentions** - type `@` in any comment to search and tag members; they get a notification
- **Reply notifications** - replying to a comment notifies the original author
- **Soft-delete** - deleting a comment with replies shows "Dieser Kommentar wurde gelöscht" instead of removing the whole thread

#### Notes
- **Notes on inventory items, member profiles, and events** - managers can keep internal notes with version history
- Member profile notes are only visible to managers

#### Feeds (iCal, RSS, Atom)
- **iCal feed** - subscribe to your events in Thunderbird, Outlook, Google Calendar, or any calendar app
- **RSS and Atom feeds** - follow your notifications in any feed reader
- **Feed management** - generate, regenerate, or revoke your feed token; toggle which notification types appear in feeds
- Dashboard shows a reminder when feeds are not set up or inactive

#### Event Templates
- **Reusable templates** - save and load event templates with all fields, attendance settings, and registration limits
- **Quick fields** - Ort, Treffpunkt, and Thema quick-add buttons in the field editor

#### Federated Events
- **Cross-station event sharing** - share events with federation partners
- **Remote registration** - register for events at partner stations
- Partner station events shown on the upcoming events page

#### Federated Wiki
- **Shared wiki browsing** - browse files and folders from partner stations
- **Federated search** - search queries partner stations in parallel
- **Partner filter** - show only content from a specific partner

#### Public Calendar & Station View
- **Public calendar** - expose an event calendar for visitors without an account
- **Public station page** - unified public view with calendar and wiki tabs
- Event fields can be marked as public or internal

#### Event Categories
- Create, edit, reorder, and delete event categories
- Configure how many events each category shows on the overview
- Mark categories as public for the public calendar

#### Registrations
- **Grouped view** - registrations grouped by event, sorted by deadline
- **Fairness table** - acceptance/denial ratio per member for fair decision-making
- **Registration limit** - cap the number of accepted registrations per event
- **Deadline notifications** - managers are notified when a deadline expires with pending registrations

#### Inventory
- **Item detail page** - view item metadata, current assignment, full history, and manager notes

#### Theming
- **New themes** - color blind accessible themes and fire theme
- **Feel setting** - choose between rounded or cornered UI style
- **Hierarchical settings** - instance, station, and user each pick their theme; each level can lock for the level below

#### Problem Reports
- **Report a problem** - floating bug icon on all station pages; automatically captures page, roles, and recent requests
- **Admin review** - view, acknowledge, and delete problem reports

#### Admin Settings
- **Legal documents** - edit privacy policy, terms of service, consent text, and imprint
- **Mailing settings** - configure SMTP in the admin UI

### Improvements

- New help pages for theming, sessions, notifications, modules, import, federation, comments, templates, notes, categories, legal, and mailing
- iCal and RSS/Atom setup guides for Thunderbird, Outlook, Android, and iOS
- News has a dedicated detail page with always-visible comments
- Clicking a notification links directly to the relevant page and auto-acknowledges
- Sidebar headers are now clickable and collapsible
- Item names in inventory tables link to the detail page
- Admin and station settings split into focused sub-views
- Improved landing page
- **Form answer validation** - submitted answers are now validated against question rules (option range, multi-select limits, rating scale, ranking order, likert bounds)
- Absences visible to both event and attendance managers

### Bug Fixes

- Fixed @mentions not matching between frontend and backend
- Fixed deleting a comment removing all replies - now soft-deletes
- Fixed news author being notified on every comment instead of only on replies
- Fixed wiki share links pointing to the wrong URL
- Fixed federated wiki files navigating to a non-existent local file
- Fixed absences section visible to non-managers on event detail
- Fixed past event registrations appearing on the dashboard
- Fixed modal component warnings

---

### Technical Changes

#### Architecture
- **Domain event system** - `DomainEventBus` with Guice multibinding; 19 event handlers decouple notification logic from routes
- Services publish events after state changes; handlers create notifications
- Notifications no longer created in route handlers

#### Code Quality
- All `String config` fields replaced with typed records (`ProfileFieldConfig`, `EventFieldConfig`, `AttendanceFieldConfig`, `FormQuestionConfig`, `WaitingListFieldConfig`) with `parse()`/`toJson()`
- All `String *Type` fields replaced with proper enums (`ProfileFieldType`, `EventFieldType`, `AttendanceFieldType`, `NoteEntityType`, `CommentEntityType`, `FilterTableType`, `ContentType`, `ChangeType`)
- `QuizService.createQuestion()` accepts `QuestionConfig` instead of raw JSON
- `FormQuestionConfig.validate(FormAnswerValue)` validates answers per question type on submission
- `MultiLimitType` enum replaces raw `String multiLimitType` (NONE, AT_MOST, AT_LEAST, EXACTLY)
- Unified `QuestionType` enum - removed duplicate inner `FormQuestion.QuestionType`
- Removed dead `NewsCommented` event (superseded by `CommentCreated`)

#### Frontend Components
- `InfiniteReel`, `PublicEventList`, `DiffView`, `ThemeSelector`, `NoteEditor` components
- Comment highlight via `?comment=123` query param
- Lightweight `GET /station-members/completions` endpoint for @mention autocomplete

#### Infrastructure
- JaCoCo coverage enforcement: 95% repositories, 90% services, 80% handlers
- Unit tests for all 19 domain event handlers
- Parallel CI test jobs (`testRepositories`, `testServices`, `testOther`)
- Coverage verification across parallel CI jobs
- Javadoc verification in CI
- Comprehensive service test suite (attendance, auth, batch events, comments, consent, federation, fields, templates, feeds, forms, wiki, notes, profiles, quiz, registrations, applications, protocols, settings)
- Database patch 5: public columns for stations, categories, events, fields, boards, problem reports, feed tracking

---

## v26.4.0

### New Features

#### Event Batch Import/Creation
- **Batch event creation** - create multiple events at once with a multi-step wizard (schedule, edit, confirm)
- **Date generation** - auto-generate recurring date ranges by count, interval, and event type
- **Batch edit table** - spreadsheet-style editing of generated events before creation
- **Event layouts** - reusable field templates for consistent event configuration across batch and single creation
- **Layout management view** - dedicated view for creating/editing event layouts with field configuration
- **Event filter bar** - filter upcoming events by category and other criteria
- **Events by category** - categorized display in the event index view
- **Registration stats panel** - fairness statistics for event registration acceptance/denial decisions (accepted/denied ratio per member)

#### Federation System
- **Multi-station federation** - connect with other stations to share content (Wiki, Quiz catalogs, Test Protocols)
- **Partnership management** - create, suspend, resume, or end federation partnerships
- **Capability configuration** - control which content types can be shared per direction (import/export) per partner
- **Cross-instance federation** - RSA-signed HTTP communication between separate Ember instances
- **Shared content browsing** - browse wiki files, quiz catalogs, and protocols shared by partners
- **One-click content copy** - copy federated content to your own station
- **Metadata caching** - browse federated content even when remote instance is temporarily unavailable
- **Webhook notifications** - real-time change notification between federated instances
- **Sync polling** - change log based sync for detecting content updates

#### Inventory Lending
- **Lending requests** - request inventory items from federated partner stations with date ranges
- **Request lifecycle** - REQUESTED → APPROVED → LENT → RETURNED → CLOSED workflow
- **Item assignment** - assign specific items to approved lending requests
- **Built-in messaging** - chat between requesting and owning stations with system messages
- **Inventory blocking** - block inventories or items during date ranges to prevent lending
- **Available browsing** - browse available inventory from partners with date filtering and search
- **Lent-out tracking** - view currently lent out items per inventory
- **Lending blocks** - tile-based creation UI supporting multiple inventories and items per block

#### Federation Discovery
- **Discovery registry** - stations can opt into being discoverable (none/instance/public visibility)
- **Public discovery page** (`/discovery`) - browse discoverable stations without login
- **Pairing codes** - stateless codes (`ember-BASE64(uid)-BASE64(host)`) for requesting federation
- **Station invite codes** - manager-generated codes that auto-activate (consent already given)
- **Pair requests** - discovery codes create pending requests that target station must accept/decline
- **Pair request management** - view and accept/decline incoming federation requests

#### Public Wiki
- **Public wiki mode** - OFF, ALLOW_ALL, or DENY_ALL per station
- **Per-file/folder visibility override** - override the global mode for individual items
- **Public browsing** - unauthenticated access to browse, read, and search public wiki content
- **Public file viewer** - rendered markdown, PDF download, image display, YouTube embeds
- **Full-text search** - PostgreSQL tsvector search on public content with snippets

#### Unified Restrictions System
- **Consolidated architecture** - single restriction table per entity type replacing scattered tables
- **Flexible modes** - AND/OR logic for combining role, group, tag, and member restrictions
- **Role hierarchy** - transitive permission inheritance in PostgreSQL (MANAGER → TEAM → LOGIN)
- **Manager bypass** - management roles automatically bypass restrictions in their domain
- **Database functions** - efficient PL/pgSQL restriction checking with member identity resolution

#### Quiz AI Generation
- **AI-powered question generation** - generate quiz questions and wrong answers via AI providers
- **Batch generation** - generate multiple questions per category with context awareness
- **Custom prompts** - override default prompts per generation batch
- **Async job processing** - long-running generation with polling for results

#### Quiz CSV Import
- **CSV file import** - import questions from CSV into quiz catalogs
- **Column mapping** - flexible mapping of CSV columns to question fields
- **Custom separators** - configure separators for columns and multi-answer fields

#### API Monitoring (Admin)
- **Request logging** - all API requests logged with method, path, status code, and duration
- **Performance dashboard** - slowest/fastest endpoints, hourly stats, status code breakdown
- **Endpoint detail view** - drill into individual endpoints for response time charts and request history
- **Problem log** - application-wide problem logging with acknowledge/filter functionality

#### GDPR Export Improvements
- **ZIP format** - data export downloads as ZIP instead of plain JSON
- **PDF summary** - human-readable Typst-generated PDF with account info, memberships, inventory
- **User files included** - wiki files created by the user bundled in the ZIP

#### Station Export/Import
- **UUID preservation** - station UUID preserved during transfer (federation codes survive)
- **Wiki export** - wiki folders, files, content, and version history in station transfer
- **Logo export** - station logo transferred as base64

### Improvements

#### Frontend Architecture
- **Component library expansion** - 30+ new base components (Table, Typography, Display, Input, Discovery)
- **Convention linting** - automated checks for raw HTML elements, CSS class count, repeated patterns, file size
- **Help center linting** - validates every route has a corresponding help article
- **Icon linting** - verifies all FontAwesome icons are properly registered
- **View decomposition** - large views split into focused sub-components (Attendance, Inventory, Members, Quiz, Wiki)
- **Style guide** - updated `/style` page showcasing all base components

#### Wiki
- **Edit modals** - improved file/folder editing with restrictions, tags, and public visibility

#### Attendance
- **Session view refactoring** - decomposed into toolbar, header, member list, check mode, summary, and fields panels
- **Rapid check mode** - fast check-in/out workflow

#### Events
- **Export modal** - configurable event data export

#### Waiting List
- **Detail sub-views** - separated into overview, waiting, invites, testing, and finished sections

#### Theme & UI
- **Theme initialization fix** - dark/light mode applies correctly on first visit
- **Dark mode chart colors** - fixed ECharts label colors in dark mode
- **Station switcher** - improved station selection UI in footer

#### Quiz
- **Question point calculation rework** - improved scoring logic for quiz questions
- **Code cleanup** - refactored quiz configuration editors and catalog views

#### Federation
- **Webhook service cleanup** - improved reliability and code quality
- **Federation service refactoring** - cleaner entity handling with proper enums for ChangeType and ContentType
- **HTTP client improvements** - better error handling in federation communication

#### Admin
- **Station management** - enhanced with federation, discovery, and module settings
- **Docker workflow** - releases tag as `latest`, pushes to `main` tag as `dev`

### Security & Technical

- **Station-scoped access enforcement** - all entity read/write operations now validate that the authenticated user belongs to the correct station, preventing cross-station data access even with a valid session
- **Repository hardening** - queries now consistently filter by station ID to prevent unauthorized cross-station reads (Events, News, Members, Forms, Inventory, Wiki, Attendance, Groups, Tags, Waiting List, Federation)
- **RSA-2048 signing** - federation requests cryptographically signed
- **Station UUIDs** - external identifiers prevent enumeration
- **Role hierarchy enforcement** - database-level transitive permission checking
- **Private key per station** - generated at station creation

### Privacy Policy

- Updated data export description to reflect ZIP+PDF+files format (Art. 15 and Art. 20 GDPR)

### Infrastructure

- **Renovate** - automated dependency updates with 14-day stabilization, auto-merge for minor/patch
- **Database patches 4-6** - federation tables, unified restrictions, role hierarchy, API logging, discovery settings

### Bug Fixes

- Fixed admin problems view not truncating error messages
- Fixed event field editor and value input handling for new field types
- Fixed attendance service integration with event batch creation

---

## v1.2.0

### New Features

#### Test Protocols (Prüfungsprotokolle)

- **Full test protocol system** for practical exams (e.g. Jugendflamme) - create protocol templates with hierarchical sections, subsections, and individual checkboxes with 0.5 or 1 point values
- **Protocol builder**: create and edit protocols with sections, subsections, and items. Edit protocol name, description, and pass threshold. Add descriptions to sections and items
- **Test runs**: create a test run from a protocol template, select members to test by group/role/individual. Runs have OPEN/CLOSED lifecycle
- **Touch-optimized grading wizard**: step-by-step or section-selectable grading view with large touch-friendly checkboxes. Auto-saves on every check. Section selector tabs with live score progress
- **Member locking**: while a tester grades a member, others are locked out. Re-entry allowed for the same tester. Auto-unlock on exit
- **Section completion tracking**: mark sections as "tested" with checkmark indicators. Track progress per member (e.g. "5/7 Abschnitte")
- **Evaluation table**: color-coded matrix view (like the Jugendflamme CSV) with sections as rows, members as columns. Average column. Pastel color coding (green ≥90%, yellow ≥60%, orange ≥30%, red <30%). Sticky first 3 columns for horizontal scrolling. Filter for incomplete members
- **PDF exports**:
  - Per-member protocol PDF (landscape, two-column): logo + station name header, checkboxes, per-section tester names, section headers as 3-column table (Name | Prüfer | Score), right-aligned points, horizontal separator lines
  - Evaluation table PDF (landscape): full matrix with pastel cell coloring, subsection detail rows, bold sum rows with separators, station branding
  - ZIP download: all member PDFs + evaluation table in a single ZIP file
- **Demo data**: Jugendflamme Stufe 1 protocol seeded with all 7 sections (Notruf, Knoten, Schläuche, Verteiler, Strahlrohr, Erste Hilfe, Unterflurhydrant). Open run for current year + completed run from last year with randomized scores
- **Roles**: `PROTOCOL_MANAGEMENT` (create/manage protocols and runs) and `PROTOCOL_TESTER` (grade members), both included in MANAGER
- **Module**: `TEST_PROTOCOL` (toggleable per station)
- **Help center**: dedicated help page with structure explanation, grading demo, and locking description

## v1.1.0

### New Features

#### Wiki (Lernsammlung)

- **Rich text editor** (Tiptap-based) with full WYSIWYG formatting: bold, italic, underline, strikethrough, headings (H1–H3), bullet/ordered lists, blockquotes, code blocks, tables, horizontal rules, colored text, highlighted text
- **Editor refactored** into self-contained sub-components: `EditorToolbar`, `EditorTableBar`, `EditorLinkDialog`, `EditorImageDialog`, `EditorVideoDialog`, `EditorBubbleMenu`, `ImageNodeView`
- **Image support**: upload images or insert from URL, with resizable width controls directly below each image in the editor
- **Video embedding**: YouTube, Vimeo, PeerTube, Dailymotion - auto-detects provider and generates correct embed URL
- **Link dialog**: Confluence-style floating panel with wiki file search by title, folder path display, and inline text editing. Replaces native `prompt()` dialogs
- **Link tooltip**: hovering on a link shows URL, edit button, open-in-new-tab button, and unlink button
- **Table editing**: contextual toolbar for adding/removing rows and columns, sticky below the app header for long documents
- **Raw markdown toggle**: switch between rich text and raw markdown view
- **Bubble menu**: formatting toolbar on text selection; link tooltip on link hover; dismiss button to close without losing selection
- **Word document import**: upload `.docx`, `.odt`, `.rtf`, `.html` files - automatically converted to markdown via pandoc
- **PDF text extraction**: uploaded PDFs are indexed for full-text search using Apache PDFBox
- **Search improvements**: prefix matching (e.g. "Notr" matches "Notruf"), highlighted snippets with yellow `<mark>` tags, markdown/HTML stripped from snippet text
- **Related files**: "further reading" links between wiki files with add/remove UI on file detail page
- **File detail view**: shows last edit time and editor name, editable description, leaves edit mode after saving
- **Tags**: case-insensitive tag autocomplete on files and folders
- **Folder icons**: upload custom icons for folders, displayed in grid and list views. Icon updates now persist correctly in the database
- **Version history**: colored diff view with proper green/red backgrounds using `color-mix()`, version author names displayed
- **Condensed list view**: compact file browser with divider-separated rows instead of card containers
- **Binary file storage on disk**: PDFs, images, and other binary files stored in `data/kb-files/` instead of the database. Dropped `content BYTEA` column from `kb_file_content`
- **Link entries**: open in new tab instead of iframe embed
- **YouTube metadata**: fetches video title/author via oEmbed API for search indexing
- **Formatting showcase**: demo file in wiki root showing all supported editor formatting

#### Quiz System

- **Full quiz feature**: catalogs, categories, question management, test creation, grading
- **Question types**: Multiple Choice, Fill-in-the-Blank, Free Answer, Connect, Image+Text, True/False, Ordering, Enumeration
- **AI question generation**: supports OpenAI, Anthropic Claude, Google Gemini. Session-based multi-turn conversations to avoid duplicate questions. Polling endpoint for streaming results
- **CSV import**: dedicated view with 3-step flow (upload → column mapping → preview/edit). Backend CSV parsing with Apache Commons CSV. Per-question answer splitting, type-specific configuration, AI wrong answer generation
- **PDF export**: Typst-based with checkboxes, fill-in-the-blank gaps, word banks, section summaries, image embedding, page break control
- **Test lifecycle**: DRAFT → ACTIVE → CLOSED with frozen questions generated at activation. Attempt counting per student
- **Auto-grading**: MC, T/F, connect, ordering, fill-blank auto-graded on submit. Free answer/image text require manual grading
- **Config as JsonNode**: question config stored as typed JSON objects instead of raw strings

#### Waiting List

- **Full waiting list feature**: registration forms with custom fields, invite codes, scoring formulas
- **Status lifecycle**: WAITING → INVITED → TESTING → JOINED/WITHDRAWN with timestamp recording for each transition
- **Member creation**: on invite, creates station member with testing group assignment
- **Attendance tracking**: testing members added to attendance sessions via their testing group, attendance count tracked
- **Self-service**: public registration page, interest confirmation, self-withdrawal via token
- **Auto-confirmation**: scheduled daemon checks for expired confirmations, sends reminders, auto-withdraws after grace period
- **Editable registration date**: managers can edit when an entry was added to the waitlist
- **Email notifications**: registration confirmation, confirm reminder, removal warning templates (DE + EN)
- **Demo data**: seeded entries across all statuses with attendance records

#### Admin Settings

- **Platform settings view**: station registration toggle, auth config (token sizes, session duration), mailing config (SMTP), legal document editing with versioning
- **Patch notes view**: pulls releases from GitHub API, renders release notes with markdown formatting, accessible via clickable version in footer

### UI & Component Improvements

- **SelectionToggleButton**: shared component for role/group/tag toggle selections (replaces raw buttons in 6+ views: EventEditView, IndexView, EventModal, NewsEditView, AbsenceView)
- **DropdownMenuItem**: shared component for dropdown menu items (used in KnowledgeBaseView)
- **Markdown content CSS**: comprehensive `.markdown-content` class replacing non-functional `prose` classes (Tailwind Typography plugin was not installed). Covers headings, lists, quotes, tables, code blocks, images, iframes, horizontal rules, alternating table row backgrounds
- **`--border` CSS variable**: properly defined for light (`#c0c0c0`) and dark (`#3a3a3a`) modes - fixes invisible borders throughout the app
- **Search snippet highlighting**: matched terms shown with yellow `<mark>` background
- **EmberLogo component**: reusable logo display with blink animation, used across landing page, sidebar, help center, 404 pages
- **ThemePicker component**: theme color selection
- **NotFoundContent/NotFoundView**: 404 pages with branding
- **FormulaInput component**: formula editor for waiting list scoring
- **Style guide updated**: SelectionToggleButton and DropdownMenuItem added to `/style`
- **Help center**: added pages for Wiki editor, admin settings; updated existing pages

### Infrastructure

- **Data directory initialization**: legal document templates bundled in JAR, copied to `data/` on first startup if files are missing
- **`.dockerignore`**: excludes `data/`, build artifacts, and IDE files from Docker builds
- **WebP image support**: TwelveMonkeys ImageIO library for native WebP reading; graceful fallback for unsupported formats
- **Pandoc integration**: `PANDOC_BIN` env variable for document conversion (defaults to `pandoc`)
- **Strikethrough in CommonMark**: added GFM strikethrough extension to the markdown renderer
- **Request body redaction**: auth, AI, and config endpoints excluded from request/response logging
- **Shared utilities**: `CsvParser` (Apache Commons CSV), `PandocConverter`, `TextDiff` (unified diff patches), `TypstCompiler` (PDF generation)
- **Unit tests**: markdown rendering, quiz PDF export, waiting list service, score evaluator

### Bug Fixes

- Fixed diff view colors using `color-mix()` instead of broken Tailwind CSS variable opacity
- Fixed `prose` classes doing nothing - replaced with custom `.markdown-content` CSS
- Fixed markdown toggle crash (`el is null`) by using `v-show` instead of `v-if` for editor content
- Fixed link clicks opening URLs in the editor - intercepted via `editorProps.handleClick`
- Fixed horizontal rule invisible - changed border color to `color-mix(in srgb, var(--text) 25%, transparent)`
- Fixed heading buttons not working - added `clearNodes()` before `setHeading()` to exit lists/blockquotes
- Fixed P button no effect - changed to `clearNodes().setParagraph()`
- Fixed images not showing in editor - lift `<img>` out of `<p>` tags before setting editor content
- Fixed image upload for WebP - added fallback for formats ImageIO can't read
- Fixed folder icon not showing after upload - now updates `folder.iconUrl` in database
- Fixed table controls bar not appearing - moved reactive refs before `useEditor()` call
- Fixed BubbleMenu conflicts - merged two BubbleMenus into one with `shouldShow` callback
- Fixed search snippets showing tsvector tokens - now uses `ts_headline` on actual `text_content`
- Fixed demo mode station registration - disabled via `station_registration_enabled` setting

### Dependencies Added

- `@tiptap/*` (vue-3, starter-kit, extensions for table, highlight, youtube, image, color, text-style, underline, link, placeholder)
- `turndown` (HTML → Markdown conversion)
- `marked` (Markdown → HTML parsing)
- `diff` (text diffing for version history)
- Apache PDFBox 3.0.5 (PDF text extraction)
- Apache Commons CSV 1.14.0 (CSV parsing)
- TwelveMonkeys ImageIO WebP 3.13.0 (WebP image support)
- OpenAI Java SDK, Anthropic Java SDK, Google GenAI SDK (AI question generation)
- java-diff-utils 4.15 (unified diff patches)
