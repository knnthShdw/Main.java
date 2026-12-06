import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    static final int LOW_STOCK_LEVEL = 20;
    static final int EXPIRY_DAYS = 7;

    static Scanner in = new Scanner(System.in);
    static ArrayList<User> users = new ArrayList<>();
    static ArrayList<Household> households = new ArrayList<>();
    static ArrayList<DistributionEvent> events = new ArrayList<>();
    static Inventory inventory = new Inventory();
    static FileHandler files = new FileHandler();

    public static void main(String[] args) {
        files.loadAll(users, households, inventory, events);
        System.out.println("=== RELIEFTRACK: A RELIEF GOODS DISTRIBUTION SYSTEM ===");

        if (users.isEmpty()) {
            firstTimeSetup();
        }

        while (true) {
            User user = login();
            if (user == null) {
                save();
                System.out.println("Goodbye.");
                return;
            }
            System.out.println("Welcome, " + user.getUsername() + ".");
            user.displayMenu();
        }
    }

    private static void firstTimeSetup() {
        System.out.println("No accounts found. First-time setup.");
        System.out.println("Create the first Administrator account.");
        String position = askText("Position: ");
        while (true) {
            String username = ask("Username: ");
            String password = askNewPassword();

            try {
                users.add(new Administrator(username, password, position));
                break;
            } catch (InvalidDataException e) {
                System.out.println("[FAIL] " + e.getMessage());
            }
        }
        save();
        System.out.println("Account created. Please log in.");
    }

    private static User login() {
        int attemptsLeft = 3;
        while (attemptsLeft > 0) {
            String username = ask("\nUsername (or type exit to quit): ");
            if (username.equalsIgnoreCase("exit")) {
                return null;
            }
            String password = ask("Password: ");
            User user = findUser(username);
            if (user != null && user.verifyPassword(password)) {
                return user;
            }
            attemptsLeft--;
            System.out.println("Invalid username or password. Attempts left: " + attemptsLeft);
        }
        System.out.println("Too many failed attempts.");
        return null;
    }

    static User findUser(String username) {
        for (User u : users) {
            if (u.getUsername().equalsIgnoreCase(username)) {
                return u;
            }
        }
        return null;
    }

    static Household findHousehold(String id) {
        for (Household h : households) {
            if (h.getHouseholdId().equalsIgnoreCase(id)) {
                return h;
            }
        }
        return null;
    }

    static DistributionEvent chooseEvent(boolean openOnly) {
        ArrayList<DistributionEvent> list = new ArrayList<>();
        for (DistributionEvent e : events) {
            if (!openOnly || e.isOpen()) {
                list.add(e);
            }
        }
        if (list.isEmpty()) {
            System.out.println(openOnly ? "There is no open event." : "There are no events yet.");
            return null;
        }
        System.out.println("\nEvents:");
        for (int i = 0; i < list.size(); i++) {
            System.out.println((i + 1) + ". " + list.get(i).getEventName() + " (" + list.get(i).getStatus() + ")");
        }
        int choice = askInt("Choose event: ", 1, list.size());
        return list.get(choice - 1);
    }

    static void searchMenu() {
        System.out.println("\n1. Items by name   2. Items by type   3. Households by purok");
        int choice = askInt("> ", 1, 3);

        if (choice == 1) {
            printItems(inventory.search(askText("Name contains: ")));
        } else if (choice == 2) {
            int type = askInt("Type (1 Food/Water, 2 Clothing/Hygiene supply): ", 1, 2);
            printItems(inventory.search(type));
        } else {
            String purok = fixPurok(askText("Purok: "));
            boolean found = false;
            for (Household h : households) {
                if (h.getPurok().equalsIgnoreCase(purok)) {
                    System.out.println(h);
                    found = true;
                }
            }
            if (!found) {
                System.out.println("No households found.");
            }
        }
    }

    private static void printItems(ArrayList<ReliefItem> list) {
        if (list.isEmpty()) {
            System.out.println("No items found.");
        }
        for (ReliefItem item : list) {
            System.out.println(item.getItemId() + " | " + item.getDetails());
        }
    }

    static void save() {
        files.saveAll(users, households, inventory, events);
    }

    static String fixPurok(String text) {
        if (text.matches("\\d+")) {
            return "Purok " + text;
        }
        return text;
    }

    static String ask(String prompt) {
        System.out.print(prompt);
        if (!in.hasNextLine()) {
            save();
            System.exit(0);
        }
        return in.nextLine().trim().replace('|', '/');
    }

    static String askText(String prompt) {
        return ask(prompt).replace(';', ' ').replace('=', ' ').trim();
    }

    static int askInt(String prompt, int min, int max) {
        while (true) {
            String text = ask(prompt);
            try {
                int number = Integer.parseInt(text);
                if (number >= min && number <= max) {
                    return number;
                }
            } catch (NumberFormatException e) {
            }
            System.out.println("Please enter a number from " + min + " to " + max + ".");
        }
    }

    static LocalDate askDate(String prompt) {
        while (true) {
            try {
                return LocalDate.parse(ask(prompt));
            } catch (DateTimeParseException e) {
                System.out.println("Please use the format yyyy-MM-dd, for example 2027-01-15.");
            }
        }
    }

    static String askNewPassword() {
        while (true) {
            String first = ask("Password (at least 4 characters): ");
            String second = ask("Confirm password: ");
            if (first.equals(second)) {
                return first;
            }
            System.out.println("[FAIL] Passwords do not match.");
        }
    }
}

interface Storable {
    String toFileLine();
}

class InsufficientStockException extends Exception {
    public InsufficientStockException(String message) {
        super(message);
    }
}

class InvalidDataException extends Exception {
    public InvalidDataException(String message) {
        super(message);
    }
}

abstract class User implements Storable {
    private String username;
    private String password;

    public User(String username, String password) throws InvalidDataException {
        if (username == null || username.trim().isEmpty() || username.contains(" ")) {
            throw new InvalidDataException("Username cannot be empty or have spaces.");
        }
        if (password == null || password.length() < 4) {
            throw new InvalidDataException("Password must be at least 4 characters.");
        }
        this.username = username.trim();
        this.password = password;
    }

    public String getUsername() {
        return username;
    }

    public boolean verifyPassword(String attempt) {
        return password.equals(attempt);
    }

    public abstract void displayMenu();

    public abstract String getRole();

    public abstract String getExtra();

    @Override
    public String toFileLine() {
        return getRole() + "|" + username + "|" + password + "|" + getExtra();
    }
}

class Administrator extends User {
    private String position;

    public Administrator(String username, String password, String position) throws InvalidDataException {
        super(username, password);
        this.position = position;
    }

    @Override
    public String getRole() { return "ADMIN"; }

    @Override
    public String getExtra() { return position; }

    @Override
    public void displayMenu() {
        boolean running = true;
        while (running) {
            System.out.println("\n=== ADMINISTRATOR MENU (" + getUsername() + ") ===");
            System.out.println("1. Manage users   2. Create event   3. Close event");
            System.out.println("4. Inventory      5. Reports        6. Search   7. Logout");
            int choice = Main.askInt("> ", 1, 7);

            if (choice == 1) {
                manageUsers();
            } else if (choice == 2) {
                createEvent();
            } else if (choice == 3) {
                closeEvent();
            } else if (choice == 4) {
                Main.inventory.printStockReport(Main.LOW_STOCK_LEVEL, Main.EXPIRY_DAYS);
            } else if (choice == 5) {
                reports();
            } else if (choice == 6) {
                Main.searchMenu();
            } else {
                running = false;
            }
        }
        System.out.println("Logged out.");
    }

    public boolean addUser(User newUser) {
        if (Main.findUser(newUser.getUsername()) != null) {
            return false;
        }
        Main.users.add(newUser);
        return true;
    }

    private void manageUsers() {
        System.out.println("\n1. Add user   2. View users");
        int choice = Main.askInt("> ", 1, 2);

        if (choice == 2) {
            System.out.println("\nUsername        Role            Details");
            for (User u : Main.users) {
                System.out.printf("%-15s %-15s %s%n", u.getUsername(), u.getRole(), u.getExtra());
            }
            return;
        }

        int role = Main.askInt("Role (1 Administrator, 2 Volunteer): ", 1, 2);
        String username = Main.ask("Username: ");
        if (Main.findUser(username) != null) {
            System.out.println("[FAIL] Username already exists.");
            return;
        }
        String password = Main.askNewPassword();

        try {
            if (role == 1) {
                addUser(new Administrator(username, password, Main.askText("Position: ")));
                System.out.println("Administrator account created.");
            } else {
                addUser(new Volunteer(username, password, Main.askText("Assigned area: ")));
                System.out.println("Volunteer account created.");
            }
            Main.save();
        } catch (InvalidDataException e) {
            System.out.println("[FAIL] " + e.getMessage());
        }
    }

    public void createEvent() {
        String name = Main.askText("Event name: ");
        if (name.isEmpty()) {
            System.out.println("[FAIL] Event name cannot be empty.");
            return;
        }
        DistributionEvent event = new DistributionEvent(name);

        String areaText = Main.askText("Affected areas (comma-separated, for example Purok 1, Purok 2): ");
        for (String area : areaText.split(",")) {
            if (!area.trim().isEmpty()) {
                event.addArea(Main.fixPurok(area.trim()));
            }
        }
        if (event.getAreas().isEmpty()) {
            System.out.println("[FAIL] At least one affected area is needed.");
            return;
        }

        System.out.println("Set the package each household will receive. Leave the item name blank to finish.");
        while (true) {
            String item = Main.askText("Package item name: ");
            if (item.isEmpty()) {
                break;
            }
            if (!Main.inventory.exists(item)) {
                String answer = Main.ask("  '" + item + "' is not in the inventory. Add anyway? (Y/N): ");
                if (!answer.equalsIgnoreCase("Y")) {
                    continue;
                }
            }
            int quantity = Main.askInt("  Quantity per household: ", 1, 100000);
            event.addPackageItem(item, quantity);
        }
        if (event.getPackageItems().isEmpty()) {
            System.out.println("[FAIL] The package cannot be empty. Event not created.");
            return;
        }

        Main.events.add(event);
        Main.save();
        System.out.println("Event created and set to OPEN.");
    }

    private void closeEvent() {
        DistributionEvent event = Main.chooseEvent(true);
        if (event != null) {
            event.close();
            Main.save();
            System.out.println("Event \"" + event.getEventName() + "\" is now CLOSED.");
        }
    }

    private void reports() {
        System.out.println("\n1. Stock report   2. Event report");
        int choice = Main.askInt("> ", 1, 2);
        if (choice == 1) {
            Main.inventory.printStockReport(Main.LOW_STOCK_LEVEL, Main.EXPIRY_DAYS);
        } else {
            DistributionEvent event = Main.chooseEvent(false);
            if (event != null) {
                event.printReport(Main.households);
            }
        }
    }
}

class Volunteer extends User {
    private String assignedArea;

    public Volunteer(String username, String password, String assignedArea) throws InvalidDataException {
        super(username, password);
        this.assignedArea = assignedArea;
    }

    @Override
    public String getRole() { return "VOLUNTEER"; }

    @Override
    public String getExtra() { return assignedArea; }

    @Override
    public void displayMenu() {
        boolean running = true;
        while (running) {
            System.out.println("\n=== VOLUNTEER MENU (" + getUsername() + ") ===");
            System.out.println("1. Record donation   2. Register household");
            System.out.println("3. Distribute goods  4. Inventory   5. Search   6. Logout");
            int choice = Main.askInt("> ", 1, 6);

            if (choice == 1) {
                recordDonation();
            } else if (choice == 2) {
                registerHousehold();
            } else if (choice == 3) {
                distributeGoods();
            } else if (choice == 4) {
                Main.inventory.printStockReport(Main.LOW_STOCK_LEVEL, Main.EXPIRY_DAYS);
            } else if (choice == 5) {
                Main.searchMenu();
            } else {
                running = false;
            }
        }
        System.out.println("Logged out.");
    }

    public void registerHousehold() {
        String head = Main.askText("Head of household: ");
        String purok = Main.fixPurok(Main.askText("Purok: "));
        int members = Main.askInt("Members: ", 1, 1000);
        String id = "H-" + String.format("%03d", Main.households.size() + 1);

        try {
            Main.households.add(new Household(id, head, purok, members));
            Main.save();
            System.out.println("Registered. Household ID: " + id + "  (" + purok + ")");
        } catch (InvalidDataException e) {
            System.out.println("[FAIL] " + e.getMessage());
        }
    }

    public void recordDonation() {
        int type = Main.askInt("Item type (1 Food/Water, 2 Clothing/Hygiene supply): ", 1, 2);
        String name = Main.askText("Item name: ");
        int quantity = Main.askInt("Quantity: ", 1, 1000000);
        String unit = Main.askText("Unit (for example pcs, L, kg): ");
        String donor = Main.askText("Donor name: ");

        try {
            if (type == 1) {
                LocalDate expiry = Main.askDate("Expiry date (yyyy-MM-dd): ");
                String id = Main.inventory.nextId("F");
                Main.inventory.addStock(new FoodItem(id, name, quantity, unit, donor, expiry));
            } else {
                String description = Main.askText("Description (size, kit contents, etc.): ");
                String id = Main.inventory.nextId("S");
                Main.inventory.addStock(new SupplyItem(id, name, quantity, unit, donor, description));
            }
            Main.save();
            System.out.println("Stock updated. " + name + " now: " + Main.inventory.totalQuantity(name));
        } catch (InvalidDataException e) {
            System.out.println("[FAIL] " + e.getMessage());
        }
    }

    public void distributeGoods() {
        DistributionEvent event = Main.chooseEvent(true);
        if (event == null) {
            return;
        }
        System.out.println("Event: " + event.getEventName() + " | Package: " + event.getPackageText());
        while (true) {
            String id = Main.ask("\nEnter household ID (blank to stop): ").toUpperCase();
            if (id.isEmpty()) {
                break;
            }
            Household h = Main.findHousehold(id);
            if (event.distribute(h, Main.inventory)) {
                Main.save();
            }
        }
    }
}

abstract class ReliefItem implements Storable {
    private String itemId;
    private String name;
    private int quantity;
    private String unit;
    private String donorName;

    public ReliefItem(String itemId, String name, int quantity, String unit, String donorName)
            throws InvalidDataException {
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidDataException("Item name cannot be empty.");
        }
        if (quantity < 0) {
            throw new InvalidDataException("Quantity cannot be negative.");
        }
        this.itemId = itemId;
        this.name = name.trim();
        this.quantity = quantity;
        this.unit = unit;
        this.donorName = donorName;
    }

    public String getItemId()    { return itemId; }
    public String getName()      { return name; }
    public int getQuantity()     { return quantity; }
    public String getUnit()      { return unit; }
    public String getDonorName() { return donorName; }

    public void addQuantity(int amount) {
        if (amount > 0) {
            quantity = quantity + amount;
        }
    }

    public void deductQuantity(int amount) throws InsufficientStockException {
        if (amount > quantity) {
            throw new InsufficientStockException("Not enough " + name + " in this stock line.");
        }
        if (amount > 0) {
            quantity = quantity - amount;
        }
    }

    public abstract String getDetails();
    public abstract int getTypeNumber();

    public boolean isDistributable() {
        return true;
    }

    public boolean isExpiringSoon(int days) {
        return false;
    }

    protected String baseDetails() {
        return name + " | " + quantity + " " + unit + " | Donor: " + donorName;
    }

    protected String baseFileText() {
        return itemId + "|" + name + "|" + quantity + "|" + unit + "|" + donorName;
    }
}

class FoodItem extends ReliefItem {
    private LocalDate expiryDate;

    public FoodItem(String itemId, String name, int quantity, String unit,
                    String donorName, LocalDate expiryDate) throws InvalidDataException {
        super(itemId, name, quantity, unit, donorName);
        if (expiryDate == null) {
            throw new InvalidDataException("Food and water need an expiry date.");
        }
        this.expiryDate = expiryDate;
    }

    public boolean isExpired() {
        return expiryDate.isBefore(LocalDate.now());
    }

    @Override
    public String getDetails() {
        String text = baseDetails() + " | Expires " + expiryDate;
        if (isExpired()) {
            text = text + " (EXPIRED)";
        }
        return text;
    }

    @Override
    public int getTypeNumber() {
        return 1;
    }

    @Override
    public boolean isDistributable() {
        return !isExpired();
    }

    @Override
    public boolean isExpiringSoon(int days) {
        LocalDate limit = LocalDate.now().plusDays(days);
        return !isExpired() && !expiryDate.isAfter(limit);
    }

    @Override
    public String toFileLine() {
        return "FOOD|" + baseFileText() + "|" + expiryDate;
    }
}

class SupplyItem extends ReliefItem {
    private String description;

    public SupplyItem(String itemId, String name, int quantity, String unit,
                      String donorName, String description) throws InvalidDataException {
        super(itemId, name, quantity, unit, donorName);
        this.description = description;
    }

    @Override
    public String getDetails() {
        return baseDetails() + " | " + description;
    }

    @Override
    public int getTypeNumber() {
        return 2;
    }

    @Override
    public String toFileLine() {
        return "SUPPLY|" + baseFileText() + "|" + description;
    }
}

class Household implements Storable {
    private String householdId;
    private String headName;
    private String purok;
    private int memberCount;

    public Household(String householdId, String headName, String purok, int memberCount)
            throws InvalidDataException {
        if (headName == null || headName.trim().isEmpty()) {
            throw new InvalidDataException("Head of household cannot be empty.");
        }
        if (purok == null || purok.trim().isEmpty()) {
            throw new InvalidDataException("Purok cannot be empty.");
        }
        this.householdId = householdId;
        this.headName = headName.trim();
        this.purok = purok.trim();
        setMemberCount(memberCount);
    }

    public String getHouseholdId() { return householdId; }
    public String getHeadName()    { return headName; }
    public String getPurok()       { return purok; }
    public int getMemberCount()    { return memberCount; }

    public final void setMemberCount(int memberCount) throws InvalidDataException {
        if (memberCount < 1) {
            throw new InvalidDataException("A household must have at least 1 member.");
        }
        this.memberCount = memberCount;
    }

    @Override
    public String toFileLine() {
        return householdId + "|" + headName + "|" + purok + "|" + memberCount;
    }

    @Override
    public String toString() {
        return householdId + " | " + headName + " | " + purok + " | " + memberCount + " member(s)";
    }
}

class Inventory {
    private ArrayList<ReliefItem> items = new ArrayList<>();

    public ArrayList<ReliefItem> getItems() {
        return new ArrayList<>(items);
    }

    public void addStock(ReliefItem item) {
        items.add(item);
    }

    public boolean addStock(String name, int quantity) {
        for (ReliefItem item : items) {
            if (item.getName().equalsIgnoreCase(name)) {
                item.addQuantity(quantity);
                return true;
            }
        }
        return false;
    }

    public boolean exists(String name) {
        for (ReliefItem item : items) {
            if (item.getName().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    public int totalQuantity(String name) {
        int total = 0;
        for (ReliefItem item : items) {
            if (item.getName().equalsIgnoreCase(name)) {
                total = total + item.getQuantity();
            }
        }
        return total;
    }

    public int availableQuantity(String name) {
        int total = 0;
        for (ReliefItem item : items) {
            if (item.getName().equalsIgnoreCase(name) && item.isDistributable()) {
                total = total + item.getQuantity();
            }
        }
        return total;
    }

    public void checkStock(String name, int quantity) throws InsufficientStockException {
        int available = availableQuantity(name);
        if (available < quantity) {
            throw new InsufficientStockException("Not enough stock: " + name + " needs "
                    + quantity + ", only " + available + " available.");
        }
    }

    public void removeStock(String name, int quantity) throws InsufficientStockException {
        checkStock(name, quantity);
        int remaining = quantity;
        for (ReliefItem item : items) {
            if (remaining > 0 && item.getName().equalsIgnoreCase(name) && item.isDistributable()) {
                int take = Math.min(item.getQuantity(), remaining);
                item.deductQuantity(take);
                remaining = remaining - take;
            }
        }
    }

    public ArrayList<ReliefItem> getLowStock(int level) {
        ArrayList<ReliefItem> result = new ArrayList<>();
        for (ReliefItem item : items) {
            if (item.getQuantity() < level) {
                result.add(item);
            }
        }
        return result;
    }

    public ArrayList<ReliefItem> getExpiringSoon(int days) {
        ArrayList<ReliefItem> result = new ArrayList<>();
        for (ReliefItem item : items) {
            if (item.isExpiringSoon(days)) {
                result.add(item);
            }
        }
        return result;
    }

    public ArrayList<ReliefItem> search(String keyword) {
        ArrayList<ReliefItem> result = new ArrayList<>();
        for (ReliefItem item : items) {
            if (item.getName().toLowerCase().contains(keyword.toLowerCase())) {
                result.add(item);
            }
        }
        return result;
    }

    public ArrayList<ReliefItem> search(int type) {
        ArrayList<ReliefItem> result = new ArrayList<>();
        for (ReliefItem item : items) {
            if (item.getTypeNumber() == type) {
                result.add(item);
            }
        }
        return result;
    }

    public String nextId(String prefix) {
        int count = 0;
        for (ReliefItem item : items) {
            if (item.getItemId().startsWith(prefix)) {
                count++;
            }
        }
        return prefix + "-" + String.format("%03d", count + 1);
    }

    public void printStockReport(int lowLevel, int expiryDays) {
        System.out.println("\n--- STOCK REPORT ---");
        if (items.isEmpty()) {
            System.out.println("No items in stock yet.");
            return;
        }
        for (ReliefItem item : items) {
            System.out.println(item.getItemId() + " | " + item.getDetails());
        }
        System.out.println("\n--- ALERTS ---");
        boolean any = false;
        for (ReliefItem item : getLowStock(lowLevel)) {
            System.out.println("LOW STOCK : " + item.getName() + " (" + item.getQuantity() + " " + item.getUnit() + " left)");
            any = true;
        }
        for (ReliefItem item : getExpiringSoon(expiryDays)) {
            System.out.println("EXPIRING  : " + item.getName() + " (expires within " + expiryDays + " days)");
            any = true;
        }
        if (!any) {
            System.out.println("No alerts.");
        }
    }
}

class DistributionEvent implements Storable {
    private String eventName;
    private String status = "OPEN";
    private ArrayList<String> areas = new ArrayList<>();
    private ArrayList<String> packageItems = new ArrayList<>();
    private ArrayList<Integer> packageQuantities = new ArrayList<>();
    private ArrayList<String> servedIds = new ArrayList<>();

    public DistributionEvent(String eventName) {
        this.eventName = eventName;
    }

    public String getEventName() { return eventName; }
    public String getStatus()    { return status; }
    public boolean isOpen()      { return status.equals("OPEN"); }
    public ArrayList<String> getAreas()       { return new ArrayList<>(areas); }
    public ArrayList<String> getPackageItems() { return new ArrayList<>(packageItems); }
    public ArrayList<Integer> getPackageQuantities() { return new ArrayList<>(packageQuantities); }
    public ArrayList<String> getServedIds()   { return new ArrayList<>(servedIds); }

    public void addArea(String area) {
        areas.add(area);
    }

    public void addPackageItem(String itemName, int quantity) {
        packageItems.add(itemName);
        packageQuantities.add(quantity);
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void markServed(String householdId) {
        servedIds.add(householdId);
    }

    public void close() {
        status = "CLOSED";
    }

    public String getPackageText() {
        String text = "";
        for (int i = 0; i < packageItems.size(); i++) {
            if (i > 0) {
                text = text + ", ";
            }
            text = text + packageItems.get(i) + " x" + packageQuantities.get(i);
        }
        return text;
    }

    private boolean isInAffectedArea(Household h) {
        for (String area : areas) {
            if (area.equalsIgnoreCase(h.getPurok())) {
                return true;
            }
        }
        return false;
    }

    public boolean canServe(Household h) {
        if (h == null) {
            System.out.println("[FAIL] Household is not registered.");
            return false;
        }
        System.out.println("[PASS] Household is registered.");

        if (!isOpen()) {
            System.out.println("[FAIL] This event is closed.");
            return false;
        }
        System.out.println("[PASS] Event is open.");

        if (!isInAffectedArea(h)) {
            System.out.println("[FAIL] " + h.getPurok() + " is not an affected area.");
            return false;
        }
        System.out.println("[PASS] " + h.getPurok() + " is an affected area.");

        if (servedIds.contains(h.getHouseholdId())) {
            System.out.println("[FAIL] Already served in this event.");
            return false;
        }
        System.out.println("[PASS] Not yet served in this event.");
        return true;
    }

    public boolean distribute(Household h, Inventory inventory) {
        if (!canServe(h)) {
            System.out.println("NOT SERVED. No stock deducted.");
            return false;
        }

        try {
            for (int i = 0; i < packageItems.size(); i++) {
                inventory.checkStock(packageItems.get(i), packageQuantities.get(i));
            }
            System.out.println("[PASS] Stock is enough.");

            for (int i = 0; i < packageItems.size(); i++) {
                inventory.removeStock(packageItems.get(i), packageQuantities.get(i));
            }
        } catch (InsufficientStockException e) {
            System.out.println("[FAIL] " + e.getMessage());
            System.out.println("NOT SERVED. No stock deducted.");
            return false;
        }

        servedIds.add(h.getHouseholdId());
        System.out.println("Released: " + getPackageText());
        System.out.println("Record saved for " + h.getHouseholdId() + " (" + h.getHeadName() + ").");
        return true;
    }

    @Override
    public String toFileLine() {
        String packageText = "";
        for (int i = 0; i < packageItems.size(); i++) {
            if (i > 0) {
                packageText = packageText + ";";
            }
            packageText = packageText + packageItems.get(i) + "=" + packageQuantities.get(i);
        }
        return eventName + "|" + status + "|" + String.join(";", areas)
                + "|" + packageText + "|" + String.join(";", servedIds);
    }

    public void printReport(ArrayList<Household> allHouseholds) {
        System.out.println("\n--- EVENT REPORT ---");
        System.out.println("Event            : " + eventName + " (" + status + ")");
        System.out.println("Affected areas   : " + String.join(", ", areas));
        System.out.println("Package          : " + getPackageText());
        System.out.println("Households served: " + servedIds.size());

        if (servedIds.size() > 0) {
            String given = "";
            for (int i = 0; i < packageItems.size(); i++) {
                if (i > 0) {
                    given = given + ", ";
                }
                given = given + packageItems.get(i) + " " + (packageQuantities.get(i) * servedIds.size());
            }
            System.out.println("Total goods given: " + given);
        }

        System.out.println("Registered households in affected areas not yet served:");
        boolean any = false;
        for (Household h : allHouseholds) {
            if (isInAffectedArea(h) && !servedIds.contains(h.getHouseholdId())) {
                System.out.println("  " + h);
                any = true;
            }
        }
        if (!any) {
            System.out.println("  (none)");
        }
    }
}

class FileHandler {
    private String folder = "data";

    public void saveAll(ArrayList<User> users, ArrayList<Household> households,
                        Inventory inventory, ArrayList<DistributionEvent> events) {
        try {
            Files.createDirectories(Paths.get(folder));

            ArrayList<String> lines = new ArrayList<>();
            for (User u : users) {
                addLine(lines, u);
            }
            Files.write(Paths.get(folder, "users.txt"), lines);

            lines = new ArrayList<>();
            for (Household h : households) {
                addLine(lines, h);
            }
            Files.write(Paths.get(folder, "households.txt"), lines);

            lines = new ArrayList<>();
            for (ReliefItem item : inventory.getItems()) {
                addLine(lines, item);
            }
            Files.write(Paths.get(folder, "inventory.txt"), lines);

            lines = new ArrayList<>();
            for (DistributionEvent e : events) {
                addLine(lines, e);
            }
            Files.write(Paths.get(folder, "events.txt"), lines);

        } catch (IOException ex) {
            System.out.println("Could not save the data: " + ex.getMessage());
        }
    }

    private void addLine(ArrayList<String> lines, Storable record) {
        lines.add(record.toFileLine());
    }

    public void loadAll(ArrayList<User> users, ArrayList<Household> households,
                        Inventory inventory, ArrayList<DistributionEvent> events) {
        for (String line : readLines("users.txt")) {
            try {
                String[] f = line.split("\\|", -1);
                if (f[0].equals("ADMIN")) {
                    users.add(new Administrator(f[1], f[2], f[3]));
                } else {
                    users.add(new Volunteer(f[1], f[2], f[3]));
                }
            } catch (Exception e) {
                System.out.println("Skipped a damaged line in users.txt");
            }
        }

        for (String line : readLines("households.txt")) {
            try {
                String[] f = line.split("\\|", -1);
                households.add(new Household(f[0], f[1], f[2], Integer.parseInt(f[3])));
            } catch (Exception e) {
                System.out.println("Skipped a damaged line in households.txt");
            }
        }

        for (String line : readLines("inventory.txt")) {
            try {
                String[] f = line.split("\\|", -1);
                int quantity = Integer.parseInt(f[3]);
                if (f[0].equals("FOOD")) {
                    inventory.addStock(new FoodItem(f[1], f[2], quantity, f[4], f[5], LocalDate.parse(f[6])));
                } else {
                    inventory.addStock(new SupplyItem(f[1], f[2], quantity, f[4], f[5], f[6]));
                }
            } catch (Exception e) {
                System.out.println("Skipped a damaged line in inventory.txt");
            }
        }

        for (String line : readLines("events.txt")) {
            try {
                String[] f = line.split("\\|", -1);
                DistributionEvent event = new DistributionEvent(f[0]);
                event.setStatus(f[1]);
                for (String area : f[2].split(";")) {
                    if (!area.isEmpty()) {
                        event.addArea(area);
                    }
                }
                for (String part : f[3].split(";")) {
                    if (!part.isEmpty()) {
                        String[] pair = part.split("=");
                        event.addPackageItem(pair[0], Integer.parseInt(pair[1]));
                    }
                }
                for (String id : f[4].split(";")) {
                    if (!id.isEmpty()) {
                        event.markServed(id);
                    }
                }
                events.add(event);
            } catch (Exception e) {
                System.out.println("Skipped a damaged line in events.txt");
            }
        }
    }

    private List<String> readLines(String fileName) {
        try {
            if (Files.exists(Paths.get(folder, fileName))) {
                return Files.readAllLines(Paths.get(folder, fileName));
            }
        } catch (IOException ex) {
            System.out.println("Could not read " + fileName);
        }
        return new ArrayList<>();
    }
}
