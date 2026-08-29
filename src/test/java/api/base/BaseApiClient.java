package api.base;

import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import static io.restassured.RestAssured.given;

public abstract class BaseApiClient {

    protected final RequestSpecification requestSpec;

    protected BaseApiClient(RequestSpecification requestSpec) {
        this.requestSpec = requestSpec;
    }

    protected Response get(String path) {
        return given().spec(requestSpec).when().get(path);
    }

    protected Response post(String path, Object body) {
        return given().spec(requestSpec).body(body).when().post(path);
    }

    protected Response postWithPathParam(String path, String paramName, Object paramValue) {
        return given().spec(requestSpec).pathParam(paramName, paramValue).when().post(path);
    }

    protected Response deleteWithPathParam(String path, String paramName, Object paramValue) {
        return given().spec(requestSpec).pathParam(paramName, paramValue).when().delete(path);
    }
}
