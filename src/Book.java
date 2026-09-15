public class Book {
    private int id;
    private String title, author, isbn, category;
    private int quantity, available;

    public Book(int id, String title, String author, String isbn,
                String category, int quantity, int available) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.isbn = isbn;
        this.category = category;
        this.quantity = quantity;
        this.available = available;
    }

    // Getters
    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public String getIsbn() { return isbn; }
    public String getCategory() { return category; }
    public int getQuantity() { return quantity; }
    public int getAvailable() { return available; }
}