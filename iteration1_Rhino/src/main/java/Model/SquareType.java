package Model;

public enum SquareType { REGULAR, START, PROTECTED, ARROW, HOME, QUESTION, SURPRISE;
    public boolean protectsFromCapture(){return this==START || this==PROTECTED || this==HOME || this==SURPRISE;}
}
