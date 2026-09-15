public class Member {
    private int id;
    private String name, email, phone, address, joinDate;

    public Member(int id, String name, String email, String phone,
                  String address, String joinDate) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.joinDate = joinDate;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public String getJoinDate() { return joinDate; }
}