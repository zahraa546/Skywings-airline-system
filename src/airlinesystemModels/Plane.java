
package airlinesystemModels;


public class Plane {
    private int planeId;
    private String type;
    private int capacity;

    public Plane() {}

    public Plane(int planeId, String type, int capacity) {
        this.planeId = planeId;
        this.type = type;
        this.capacity = capacity;
    }

    // Getters and Setters
    public int getPlaneId() { return planeId; }
    public void setPlaneId(int planeId) { this.planeId = planeId; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    // THIS METHOD FIXES THE COMBOBOX DISPLAY
    @Override
    public String toString() {
        return type + " (ID: " + planeId + " | Cap: " + capacity + ")";
    }
}