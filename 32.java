import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

// Represents a complex number
class Complex {
    double real;
    double imag;

    public Complex(double real, double imag) {
        this.real = real;
        this.imag = imag;
    }

    public Complex add(Complex other) {
        return new Complex(this.real + other.real, this.imag + other.imag);
    }

    public Complex multiply(Complex other) {
        return new Complex(this.real * other.real - this.imag * other.imag,
                           this.real * other.imag + this.imag * other.real);
    }

    public Complex multiply(double scalar) {
        return new Complex(this.real * scalar, this.imag * scalar);
    }

    public double magnitudeSquared() {
        return real * real + imag * imag;
    }

    public String toString() {
        if (Math.abs(imag) < 1e-9) return String.format("%.3f", real); // If imaginary part is negligible
        if (Math.abs(real) < 1e-9) return String.format("%.3fi", imag); // If real part is negligible
        if (imag < 0) return String.format("%.3f - %.3fi", real, -imag);
        return String.format("%.3f + %.3fi", real, imag);
    }
}

// Interface for a quantum gate
interface QuantumGate {
    String getName();
    Complex[][] getMatrix();
    int getNumQubits(); // Number of qubits this gate operates on directly
}

// Hadamard Gate (H)
class HadamardGate implements QuantumGate {
    private static final Complex[][] MATRIX = {
        {new Complex(1 / Math.sqrt(2), 0), new Complex(1 / Math.sqrt(2), 0)},
        {new Complex(1 / Math.sqrt(2), 0), new Complex(-1 / Math.sqrt(2), 0)}
    };

    @Override
    public String getName() { return "H"; }
    @Override
    public Complex[][] getMatrix() { return MATRIX; }
    @Override
    public int getNumQubits() { return 1; }
}

// Pauli-X (NOT) Gate
class PauliXGate implements QuantumGate {
    private static final Complex[][] MATRIX = {
        {new Complex(0, 0), new Complex(1, 0)},
        {new Complex(1, 0), new Complex(0, 0)}
    };

    @Override
    public String getName() { return "X"; }
    @Override
    public Complex[][] getMatrix() { return MATRIX; }
    @Override
    public int getNumQubits() { return 1; }
}

// Pauli-Z Gate
class PauliZGate implements QuantumGate {
    private static final Complex[][] MATRIX = {
        {new Complex(1, 0), new Complex(0, 0)},
        {new Complex(0, 0), new Complex(-1, 0)}
    };

    @Override
    public String getName() { return "Z"; }
    @Override
    public Complex[][] getMatrix() { return MATRIX; }
    @Override
    public int getNumQubits() { return 1; }
}

// CNOT Gate (Control-NOT)
class CNOTGate implements QuantumGate {
    private static final Complex[][] MATRIX = {
        {new Complex(1, 0), new Complex(0, 0), new Complex(0, 0), new Complex(0, 0)},
        {new Complex(0, 0), new Complex(1, 0), new Complex(0, 0), new Complex(0, 0)},
        {new Complex(0, 0), new Complex(0, 0), new Complex(0, 0), new Complex(1, 0)},
        {new Complex(0, 0), new Complex(0, 0), new Complex(1, 0), new Complex(0, 0)}
    };

    @Override
    public String getName() { return "CNOT"; }
    @Override
    public Complex[][] getMatrix() { return MATRIX; }
    @Override
    public int getNumQubits() { return 2; }
}

// Represents an operation in a quantum circuit
class QuantumOperation {
    QuantumGate gate;
    int[] targetQubits; // Indices of qubits the gate acts upon

    public QuantumOperation(QuantumGate gate, int... targetQubits) {
        this.gate = gate;
        this.targetQubits = targetQubits;
        if (gate.getNumQubits() != targetQubits.length) {
            throw new IllegalArgumentException("Gate " + gate.getName() + " expects " + gate.getNumQubits() + " qubits, but " + targetQubits.length + " were provided.");
        }
    }

    public QuantumGate getGate() { return gate; }
    public int[] getTargetQubits() { return targetQubits; }
}

// Quantum Circuit - a sequence of operations
class QuantumCircuit {
    private int numQubits;
    private List<QuantumOperation> operations;

    public QuantumCircuit(int numQubits) {
        this.numQubits = numQubits;
        this.operations = new ArrayList<>();
    }

    public void addOperation(QuantumGate gate, int... targetQubits) {
        operations.add(new QuantumOperation(gate, targetQubits));
    }

    public int getNumQubits() { return numQubits; }
    public List<QuantumOperation> getOperations() { return operations; }
}

// Main simulator class
public class QuantumSimulator {
    private int numQubits;
    private Complex[] stateVector; // Stores the amplitudes of the 2^numQubits basis states
    private Random random;

    public QuantumSimulator(int numQubits) {
        if (numQubits <= 0 || numQubits > 10) { // Limit for practical simulation
            throw new IllegalArgumentException("Number of qubits must be between 1 and 10.");
        }
        this.numQubits = numQubits;
        this.stateVector = new Complex[1 << numQubits]; // 2^numQubits
        initializeState();
        this.random = new Random();
    }

    private void initializeState() {
        // Initialize all qubits to |0...0> state
        for (int i = 0; i < stateVector.length; i++) {
            stateVector[i] = new Complex(0, 0);
        }
        stateVector[0] = new Complex(1, 0); // |00...0> state has amplitude 1
    }

    public Complex[] getStateVector() {
        // Return a copy to prevent external modification
        return Arrays.copyOf(stateVector, stateVector.length);
    }

    public void applyCircuit(QuantumCircuit circuit) {
        if (circuit.getNumQubits() != this.numQubits) {
            throw new IllegalArgumentException("Circuit's qubit count does not match simulator's qubit count.");
        }

        for (QuantumOperation op : circuit.getOperations()) {
            applyGate(op.getGate(), op.getTargetQubits());
        }
    }

    private void applyGate(QuantumGate gate, int[] targetQubits) {
        Complex[][] gateMatrix = gate.getMatrix();
        int gateMatrixSize = gateMatrix.length;

        Complex[] newStateVector = new Complex[stateVector.length];
        for (int i = 0; i < stateVector.length; i++) {
            newStateVector[i] = new Complex(0, 0);
        }

        for (int i = 0; i < stateVector.length; i++) {
            if (stateVector[i].magnitudeSquared() == 0) continue;

            if (gate.getNumQubits() == 1) {
                int targetQubit = targetQubits[0];
                int col = (i >> targetQubit) & 1; // Input state of target qubit (0 or 1)

                for (int row = 0; row < gateMatrixSize; row++) { // Output state of target qubit (0 or 1)
                    int j = (i & ~(1 << targetQubit)) | (row << targetQubit); // New global state index
                    newStateVector[j] = newStateVector[j].add(stateVector[i].multiply(gateMatrix[row][col]));
                }
            } else if (gate.getNumQubits() == 2 && gate.getName().equals("CNOT")) {
                int controlQubit = targetQubits[0];
                int targetQubit = targetQubits[1];

                int controlState = (i >> controlQubit) & 1;
                int targetState = (i >> targetQubit) & 1;

                int localInputState = (controlState << 1) | targetState; // 2-bit input state for 4x4 matrix

                for (int row = 0; row < gateMatrixSize; row++) { // 2-bit output state
                    int newControlState = (row >> 1) & 1;
                    int newTargetState = row & 1;

                    int j = i;
                    j = (j & ~(1 << controlQubit)) | (newControlState << controlQubit);
                    j = (j & ~(1 << targetQubit)) | (newTargetState << targetQubit);

                    newStateVector[j] = newStateVector[j].add(stateVector[i].multiply(gateMatrix[row][localInputState]));
                }
            } else {
                 throw new UnsupportedOperationException("Gate " + gate.getName() + " with " + gate.getNumQubits() + " qubits not fully implemented yet for general multi-qubit application.");
            }
        }
        stateVector = newStateVector;
        normalizeStateVector();
    }

    private void normalizeStateVector() {
        double sumOfSquares = 0;
        for (Complex amp : stateVector) {
            sumOfSquares += amp.magnitudeSquared();
        }
        double norm = Math.sqrt(sumOfSquares);
        if (norm > 1e-9) {
            for (int i = 0; i < stateVector.length; i++) {
                stateVector[i] = stateVector[i].multiply(1 / norm);
            }
        }
    }

    public int measure() {
        double[] probabilities = new double[stateVector.length];
        double sumProbabilities = 0;
        for (int i = 0; i < stateVector.length; i++) {
            probabilities[i] = stateVector[i].magnitudeSquared();
            sumProbabilities += probabilities[i];
        }

        if (Math.abs(sumProbabilities - 1.0) > 1e-9) {
            System.err.println("Warning: Probabilities sum to " + sumProbabilities + ", normalizing for measurement.");
            for (int i = 0; i < probabilities.length; i++) {
                probabilities[i] /= sumProbabilities;
            }
        }

        double r = random.nextDouble();
        double cumulativeProbability = 0;
        for (int i = 0; i < probabilities.length; i++) {
            cumulativeProbability += probabilities[i];
            if (r <= cumulativeProbability) {
                // Collapse the state to the measured state
                initializeState();
                stateVector[i] = new Complex(1, 0);
                return i;
            }
        }
        return -1; // Should not be reached
    }

    public void printStateVector() {
        System.out.println("Current State Vector (Amplitudes):");
        for (int i = 0; i < stateVector.length; i++) {
            System.out.println("|" + String.format("%" + numQubits + "s", Integer.toBinaryString(i)).replace(' ', '0') + ">: " + stateVector[i]);
        }
    }

    public void printProbabilities() {
        System.out.println("Measurement Probabilities:");
        for (int i = 0; i < stateVector.length; i++) {
            System.out.println("|" + String.format("%" + numQubits + "s", Integer.toBinaryString(i)).replace(' ', '0') + ">: " + String.format("%.3f", stateVector[i].magnitudeSquared() * 100) + "%");
        }
    }

    public static void main(String[] args) {
        System.out.println("--- Quantum Simulator Demo ---");

        // Example 1: Single Qubit (Superposition)
        System.out.println("\n--- 1-Qubit Example: Hadamard Gate ---");
        QuantumSimulator sim1 = new QuantumSimulator(1);
        QuantumCircuit circuit1 = new QuantumCircuit(1);
        circuit1.addOperation(new HadamardGate(), 0);

        System.out.println("Initial State:");
        sim1.printStateVector();
        sim1.applyCircuit(circuit1);
        System.out.println("State after H gate:");
        sim1.printStateVector();
        sim1.printProbabilities();

        System.out.println("Measuring 10 times:");
        Map<Integer, Integer> results1 = new HashMap<>();
        for (int i = 0; i < 10; i++) {
            QuantumSimulator tempSim = new QuantumSimulator(1); // Re-prepare state for each measurement
            tempSim.applyCircuit(circuit1);
            int result = tempSim.measure();
            results1.put(result, results1.getOrDefault(result, 0) + 1);
        }
        System.out.println("Measurement Results (binary state index): " + results1);


        // Example 2: Two Qubits (Entanglement - Bell State)
        System.out.println("\n--- 2-Qubit Example: Bell State Creation ---");
        QuantumSimulator sim2 = new QuantumSimulator(2);
        QuantumCircuit circuit2 = new QuantumCircuit(2);
        circuit2.addOperation(new HadamardGate(), 0); // H on qubit 0
        circuit2.addOperation(new CNOTGate(), 0, 1); // CNOT with control 0, target 1

        System.out.println("Initial State:");
        sim2.printStateVector();
        sim2.applyCircuit(circuit2);
        System.out.println("State after H on q0, CNOT(q0, q1):");
        sim2.printStateVector();
        sim2.printProbabilities();

        System.out.println("Measuring 10 times:");
        Map<Integer, Integer> results2 = new HashMap<>();
        for (int i = 0; i < 10; i++) {
            QuantumSimulator tempSim = new QuantumSimulator(2); // Re-prepare state for each measurement
            tempSim.applyCircuit(circuit2);
            int result = tempSim.measure();
            results2.put(result, results2.getOrDefault(result, 0) + 1);
        }
        System.out.println("Measurement Results (binary state index): " + results2);


        // Example 3: Simple 3-qubit circuit with X gate
        System.out.println("\n--- 3-Qubit Example: Pauli-X on q1 ---");
        QuantumSimulator sim3 = new QuantumSimulator(3);
        QuantumCircuit circuit3 = new QuantumCircuit(3);
        circuit3.addOperation(new PauliXGate(), 1); // X on qubit 1 (middle qubit)

        System.out.println("Initial State:");
        sim3.printStateVector();
        sim3.applyCircuit(circuit3);
        System.out.println("State after X gate on q1:");
        sim3.printStateVector();
        sim3.printProbabilities();
    }
}