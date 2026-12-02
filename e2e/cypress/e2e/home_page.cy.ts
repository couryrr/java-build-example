describe("navigate to the homepage", () => {
  it("has a nav with expected links", () => {
    cy.visit("http://localhost:8080");
    cy.get("nav")
      .should("be.visible")
      .within(() => {
        cy.get("ul").should("have.length", 2);
        cy.get('[data-cy="nav-links"]').within(() => {
          cy.get("li a").should("have.length", 3);
          cy.get('a[href="/home"]').should("be.visible");
          cy.get('a[href="/blog"]').should("be.visible");
          cy.get('a[href="/projects"]').should("be.visible");
          cy.get('a[href="/admin"]').should("not.be.visible");
        });
      });
  });
});
