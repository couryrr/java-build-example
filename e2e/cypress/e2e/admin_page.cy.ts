describe("navigate to the admin", () => {
  it("has a form", () => {
    cy.visit("http://localhost:8080/admin");
    cy.get('[data-cy="blog-form"]').should("be.visible")
    const title = cy.get('[data-cy="blog-title"]').should("be.visible")
    const slug = cy.get('[data-cy="blog-slug"]').should("be.visible")
    const file = cy.get('[data-cy="blog-md-file"]').should("be.visible")
    const submit = cy.get('[data-cy="blog-upload"]')
    
    title.click().type("test")
    slug.click().type("test")
    file.selectFile("/mnt/c/Users/Coury/Documents/Blog/pytest-mocking-sdk-clients.md")
    submit.click()
        
    cy.get("h1").contains("woo!")
    
  })
})