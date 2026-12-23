package airlinesystemModels;

import java.math.BigDecimal;

public class Service {
    private int serviceId;
    private String name;
    private String description;
    private BigDecimal price;
    private boolean active;

    public Service() {}

    public Service(int serviceId, String name, String description, BigDecimal price, boolean active) {
        this.serviceId = serviceId;
        this.name = name;
        this.description = description;
        this.price = price;
        this.active = active;
    }

    public int getServiceId() { return serviceId; }
    public void setServiceId(int serviceId) { this.serviceId = serviceId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    @Override
    public String toString() {
        return name + " ($" + price + ")";
    }
}