/*
 * SmartHome.java
 * A compact, single-file Java example that models a simple smart home system.
 * Features:
 * - Device interface and concrete devices (Light, Thermostat, SecurityCamera)
 * - SmartHomeController to manage devices and schedule actions
 * - Uses ScheduledExecutorService to simulate timed automation
 *
 * How to run:
 * 1) Save this file as SmartHome.java
 * 2) Compile: javac SmartHome.java
 * 3) Run:     java SmartHome
 *
 * This code is meant for demonstration and can be extended to add real network
 * connectivity, persistence, or integration with voice assistants or mobile apps.
 */

import java.util.*;
import java.util.concurrent.*;

// Device interface: every smart home device implements these basic operations
interface Device {
    String getId();
    String getName();
    boolean isOn();
    void turnOn();
    void turnOff();
    String status();
}

// BaseDevice: convenience partial implementation
abstract class BaseDevice implements Device {
    protected final String id;
    protected final String name;
    protected volatile boolean on = false;

    protected BaseDevice(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public boolean isOn() { return on; }

    public void turnOn() { on = true; }
    public void turnOff() { on = false; }

    public String status() {
        return String.format("%s [%s] - %s", name, id, on ? "ON" : "OFF");
    }
}

// Light device with brightness
class Light extends BaseDevice {
    private int brightness; // 0 - 100

    public Light(String id, String name) {
        super(id, name);
        this.brightness = 100;
    }

    public void setBrightness(int value) {
        brightness = Math.max(0, Math.min(100, value));
        if (brightness == 0) turnOff(); else turnOn();
    }

    public int getBrightness() { return brightness; }

    @Override
    public String status() {
        return String.format("%s [%s] - %s (brightness=%d%%)", name, id, on ? "ON" : "OFF", brightness);
    }
}

// Thermostat device with target temperature
class Thermostat extends BaseDevice {
    private double targetTemperature; // in Celsius
    private double currentTemperature;

    public Thermostat(String id, String name, double currentTemp) {
        super(id, name);
        this.currentTemperature = currentTemp;
        this.targetTemperature = currentTemp;
    }

    public void setTargetTemperature(double temp) {
        targetTemperature = temp;
        turnOn();
    }

    public double getTargetTemperature() { return targetTemperature; }
    public double getCurrentTemperature() { return currentTemperature; }

    // Simulate small temperature change toward the target
    public void simulateTick() {
        if (!on) return;
        double diff = targetTemperature - currentTemperature;
        currentTemperature += Math.signum(diff) * Math.min(0.2, Math.abs(diff));
        if (Math.abs(targetTemperature - currentTemperature) < 0.05) {
            // reached
            turnOff();
        }
    }

    @Override
    public String status() {
        return String.format("%s [%s] - %s (current=%.2f°C target=%.2f°C)", name, id, on ? "ACTIVE" : "IDLE", currentTemperature, targetTemperature);
    }
}

// SecurityCamera device
class SecurityCamera extends BaseDevice {
    private boolean recording = false;

    public SecurityCamera(String id, String name) {
        super(id, name);
    }

    public void startRecording() {
        recording = true;
        turnOn();
    }

    public void stopRecording() {
        recording = false;
        // camera can stay powered on but not recording; here we'll turn off to save power
        turnOff();
    }

    public boolean isRecording() { return recording; }

    @Override
    public String status() {
        return String.format("%s [%s] - %s (recording=%s)", name, id, on ? "ON" : "OFF", recording);
    }
}

// The controller that manages devices and scheduling
class SmartHomeController {
    private final Map<String, Device> devices = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);

    public void addDevice(Device d) {
        devices.put(d.getId(), d);
    }

    public void removeDevice(String id) {
        devices.remove(id);
    }

    public Optional<Device> getDevice(String id) {
        return Optional.ofNullable(devices.get(id));
    }

    public Collection<Device> listDevices() {
        return Collections.unmodifiableCollection(devices.values());
    }

    // Simple actions
    public void turnOn(String id) {
        getDevice(id).ifPresent(Device::turnOn);
    }
    public void turnOff(String id) {
        getDevice(id).ifPresent(Device::turnOff);
    }

    public void setLightBrightness(String id, int value) {
        getDevice(id).filter(d -> d instanceof Light).ifPresent(d -> ((Light)d).setBrightness(value));
    }

    public void setTargetTemperature(String id, double temp) {
        getDevice(id).filter(d -> d instanceof Thermostat).ifPresent(d -> ((Thermostat)d).setTargetTemperature(temp));
    }

    public void startCameraRecording(String id) {
        getDevice(id).filter(d -> d instanceof SecurityCamera).ifPresent(d -> ((SecurityCamera)d).startRecording());
    }

    public void stopCameraRecording(String id) {
        getDevice(id).filter(d -> d instanceof SecurityCamera).ifPresent(d -> ((SecurityCamera)d).stopRecording());
    }

    // Schedule a runnable after given delay (seconds)
    public ScheduledFuture<?> schedule(Runnable task, long delaySeconds) {
        return scheduler.schedule(task, delaySeconds, TimeUnit.SECONDS);
    }

    // Schedule periodic thermostat simulation ticks
    public void startThermostatSimulation() {
        scheduler.scheduleAtFixedRate(() -> {
            devices.values().stream().filter(d -> d instanceof Thermostat).forEach(d -> ((Thermostat)d).simulateTick());
        }, 1, 1, TimeUnit.SECONDS);
    }

    // Graceful shutdown
    public void shutdown() {
        try {
            scheduler.shutdownNow();
            scheduler.awaitTermination(1, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

// Demo: create a few devices, schedule actions, and print statuses
public class SmartHome {
    public static void main(String[] args) throws InterruptedException {
        SmartHomeController controller = new SmartHomeController();

        Light livingRoom = new Light("light-1", "Living Room Light");
        Light kitchen = new Light("light-2", "Kitchen Light");
        Thermostat hallThermo = new Thermostat("thermo-1", "Hall Thermostat", 22.0);
        SecurityCamera frontCam = new SecurityCamera("cam-1", "Front Door Camera");

        controller.addDevice(livingRoom);
        controller.addDevice(kitchen);
        controller.addDevice(hallThermo);
        controller.addDevice(frontCam);

        // Start thermostat simulation ticks
        controller.startThermostatSimulation();

        // Basic commands
        controller.turnOn(livingRoom.getId());
        controller.setLightBrightness(kitchen.getId(), 70);
        controller.setTargetTemperature(hallThermo.getId(), 24.0);

        // Schedule: turn off living room light after 10 seconds
        controller.schedule(() -> {
            System.out.println("[Scheduler] Turning off Living Room Light");
            controller.turnOff(livingRoom.getId());
        }, 10);

        // Schedule: start camera recording after 3 seconds for 8 seconds
        controller.schedule(() -> {
            System.out.println("[Scheduler] Starting Front Door Camera recording");
            controller.startCameraRecording(frontCam.getId());
        }, 3);

        controller.schedule(() -> {
            System.out.println("[Scheduler] Stopping Front Door Camera recording");
            controller.stopCameraRecording(frontCam.getId());
        }, 11);

        // Print statuses periodically for demo purposes
        ScheduledExecutorService printer = Executors.newSingleThreadScheduledExecutor();
        final Runnable printerTask = new Runnable() {
            int ticks = 0;
            public void run() {
                System.out.println("\n--- Smart Home Status (tick=" + ticks++ + ") ---");
                controller.listDevices().forEach(d -> System.out.println(d.status()));
                if (ticks > 13) {
                    System.out.println("\nDemo finished. Shutting down.");
                    printer.shutdown();
                    controller.shutdown();
                }
            }
        };
        printer.scheduleAtFixedRate(printerTask, 0, 1, TimeUnit.SECONDS);

        // Wait until demo printer shuts down
        printer.awaitTermination(20, TimeUnit.SECONDS);
    }
}
