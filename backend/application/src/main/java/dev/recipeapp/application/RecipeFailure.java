package dev.recipeapp.application;

/** Safe, stable failure codes; never carry recipe text or an SDK exception message. */
public final class RecipeFailure extends RuntimeException {
    public enum Code {
        VALIDATION_ERROR, VERSION_CONFLICT, UNAUTHENTICATED, NOT_FOUND, PROFILE_REQUIRED,
        ACCOUNT_DELETING, ACCOUNT_INACTIVE, STORAGE_UNAVAILABLE, INTERNAL_ERROR
    }
    private final Code code;
    public RecipeFailure(Code code) { super(code.name()); this.code = code; }
    public RecipeFailure(Code code, Throwable cause) { super(code.name(), cause); this.code = code; }
    public Code code() { return code; }
}
